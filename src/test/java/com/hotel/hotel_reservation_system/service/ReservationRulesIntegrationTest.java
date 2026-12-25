package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.reservation.AssignRoomRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.CreateReservationRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationGuestRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.UpdateReservationRequest;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationResponse;
import com.hotel.hotel_reservation_system.enums.ReservationSource;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.RoomStatus;
import com.hotel.hotel_reservation_system.enums.RoomTypeCategory;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.Room;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.ReservationStatusHistoryRepository;
import com.hotel.hotel_reservation_system.repository.RoomRepository;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {
    "spring.flyway.enabled=true",
    "spring.jpa.hibernate.ddl-auto=validate",
    "spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect",
    "spring.datasource.driver-class-name=org.postgresql.Driver"
})
class ReservationRulesIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17")
        .withDatabaseName("hotel_reservation_rules_test")
        .withUsername("test")
        .withPassword("test");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private ReservationService reservationService;
    @Autowired
    private CustomerReservationService customerReservationService;
    @Autowired
    private AvailabilityService availabilityService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoomTypeRepository roomTypeRepository;
    @Autowired
    private RoomRepository roomRepository;
    @Autowired
    private ReservationRepository reservationRepository;
    @Autowired
    private ReservationStatusHistoryRepository reservationStatusHistoryRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void overlappingReservationsReduceAvailabilityAndCheckoutDayDoesNotOverlap() {
        User customer = customer();
        RoomType roomType = roomType(2);
        room(roomType, RoomStatus.READY);
        LocalDate checkIn = LocalDate.now(ZoneOffset.UTC).plusDays(10);
        LocalDate checkOut = checkIn.plusDays(3);

        assertThat(availabilityService.getAvailability(roomType.getId(), checkIn, checkOut).getAvailableRooms()).isEqualTo(1);

        saveReservation(customer, roomType, checkIn, checkOut, ReservationStatus.CONFIRMED, null);

        assertThat(availabilityService.getAvailability(roomType.getId(), checkIn, checkOut).getAvailableRooms()).isZero();
        assertThat(availabilityService.getAvailability(roomType.getId(), checkOut, checkOut.plusDays(2)).getAvailableRooms()).isEqualTo(1);
    }

    @Test
    void expiredPendingAndCanceledReservationsDoNotBlockAvailability() {
        User customer = customer();
        RoomType roomType = roomType(2);
        room(roomType, RoomStatus.READY);
        LocalDate checkIn = LocalDate.now(ZoneOffset.UTC).plusDays(20);
        LocalDate checkOut = checkIn.plusDays(2);

        saveReservation(customer, roomType, checkIn, checkOut, ReservationStatus.PENDING,
                LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1));
        assertThat(availabilityService.getAvailability(roomType.getId(), checkIn, checkOut).getAvailableRooms()).isEqualTo(1);

        saveReservation(customer, roomType, checkIn, checkOut, ReservationStatus.CANCELED, null);
        assertThat(availabilityService.getAvailability(roomType.getId(), checkIn, checkOut).getAvailableRooms()).isEqualTo(1);
    }

    @Test
    void maintenanceRoomsAreExcludedFromAvailability() {
        RoomType roomType = roomType(2);
        room(roomType, RoomStatus.MAINTENANCE);
        LocalDate checkIn = LocalDate.now(ZoneOffset.UTC).plusDays(30);
        LocalDate checkOut = checkIn.plusDays(2);

        assertThat(availabilityService.getAvailability(roomType.getId(), checkIn, checkOut).getAvailableRooms()).isZero();
    }

    @Test
    void twoConcurrentReservationsCannotUseTheSameSingleRoom() throws Exception {
        User customer = customer();
        RoomType roomType = roomType(2);
        room(roomType, RoomStatus.READY);
        LocalDate checkIn = LocalDate.now(ZoneOffset.UTC).plusDays(40);
        LocalDate checkOut = checkIn.plusDays(2);

        authenticate(customer);
        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<ReservationResponse> first = executor.submit(() -> {
                authenticate(customer);
                start.await();
                return reservationService.create(createRequest(roomType.getId(), checkIn, checkOut, UUID.randomUUID().toString()));
            });
            Future<ReservationResponse> second = executor.submit(() -> {
                authenticate(customer);
                start.await();
                return reservationService.create(createRequest(roomType.getId(), checkIn, checkOut, UUID.randomUUID().toString()));
            });
            start.countDown();

            int successes = 0;
            int conflicts = 0;
            for (Future<ReservationResponse> future : List.of(first, second)) {
                try {
                    future.get(30, TimeUnit.SECONDS);
                    successes++;
                } catch (ExecutionException exception) {
                    if (exception.getCause() instanceof ConflictException) {
                        conflicts++;
                    } else {
                        throw exception;
                    }
                }
            }

            assertThat(successes).isEqualTo(1);
            assertThat(conflicts).isEqualTo(1);
            Integer count = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM reservations WHERE room_type_id = ?",
                    Integer.class,
                    roomType.getId()
            );
            assertThat(count).isEqualTo(1);
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void expiryJobExpiresPendingReservationsAndWritesHistory() {
        User customer = customer();
        RoomType roomType = roomType(2);
        Reservation reservation = saveReservation(
                customer,
                roomType,
                LocalDate.now(ZoneOffset.UTC).plusDays(12),
                LocalDate.now(ZoneOffset.UTC).plusDays(14),
                ReservationStatus.PENDING,
                LocalDateTime.now(ZoneOffset.UTC).minusMinutes(1)
        );

        reservationService.expirePendingReservations();

        Reservation expired = reservationRepository.findById(reservation.getId()).orElseThrow();
        assertThat(expired.getStatus()).isEqualTo(ReservationStatus.EXPIRED);
        assertThat(reservationStatusHistoryRepository.findByReservationIdOrderByCreatedAtAsc(reservation.getId()))
                .singleElement()
                .satisfies(history -> {
                    assertThat(history.getPreviousStatus()).isEqualTo(ReservationStatus.PENDING);
                    assertThat(history.getNewStatus()).isEqualTo(ReservationStatus.EXPIRED);
                });
    }

    @Test
    void confirmAndCheckInFlowWritesStatusHistory() {
        User customer = customer();
        User staff = staff(StaffDuty.FRONT_DESK);
        RoomType roomType = roomType(2);
        room(roomType, RoomStatus.READY);
        LocalDate checkIn = LocalDate.now(ZoneOffset.UTC);
        Reservation reservation = saveReservation(
                customer,
                roomType,
                checkIn,
                checkIn.plusDays(1),
                ReservationStatus.PENDING,
                LocalDateTime.now(ZoneOffset.UTC).plusMinutes(15)
        );

        authenticate(staff);
        var confirmed = reservationService.confirm(reservation.getBookingReference());
        assertThat(confirmed.getStatus()).isEqualTo(ReservationStatus.CONFIRMED);
        assertThat(confirmed.getTimeline()).last().extracting("status").isEqualTo(ReservationStatus.CONFIRMED);

        var checkedIn = reservationService.checkIn(reservation.getBookingReference());
        assertThat(checkedIn.getStatus()).isEqualTo(ReservationStatus.CHECKED_IN);
        assertThat(checkedIn.getTimeline()).last().extracting("status").isEqualTo(ReservationStatus.CHECKED_IN);
    }

    @Test
    void checkInIgnoresNonOverlappingFutureAssignment() {
        User customer = customer();
        User frontDesk = staff(StaffDuty.FRONT_DESK);
        RoomType roomType = roomType(2);
        Room room = room(roomType, RoomStatus.READY);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);

        Reservation future = saveReservation(
                customer,
                roomType,
                today.plusMonths(2),
                today.plusMonths(2).plusDays(2),
                ReservationStatus.CONFIRMED,
                null
        );
        AssignRoomRequest assign = new AssignRoomRequest();
        assign.setRoomId(room.getId());
        authenticate(frontDesk);
        reservationService.assignRoom(future.getBookingReference(), assign);

        Reservation arriving = saveReservation(
                customer,
                roomType,
                today,
                today.plusDays(1),
                ReservationStatus.PENDING,
                LocalDateTime.now(ZoneOffset.UTC).plusMinutes(15)
        );
        reservationService.confirm(arriving.getBookingReference());

        var checkedIn = reservationService.checkIn(arriving.getBookingReference());

        assertThat(checkedIn.getStatus()).isEqualTo(ReservationStatus.CHECKED_IN);
        assertThat(roomRepository.findById(room.getId()).orElseThrow().getStatus())
                .isEqualTo(RoomStatus.OCCUPIED);
    }

    @Test
    void customerCanCancelOwnReservation() {
        User customer = customer();
        RoomType roomType = roomType(2);
        Reservation reservation = saveReservation(
                customer,
                roomType,
                LocalDate.now(ZoneOffset.UTC).plusDays(15),
                LocalDate.now(ZoneOffset.UTC).plusDays(17),
                ReservationStatus.CONFIRMED,
                null
        );

        authenticate(customer);
        var canceled = reservationService.cancel(reservation.getBookingReference());

        assertThat(canceled.getStatus()).isEqualTo(ReservationStatus.CANCELED);
        assertThat(canceled.getTimeline()).last().extracting("status").isEqualTo(ReservationStatus.CANCELED);
    }

    @Test
    void modificationRechecksAvailabilityAndRejectsOverlappingDates() {
        User customer = customer();
        User other = customer();
        RoomType roomType = roomType(2);
        room(roomType, RoomStatus.READY);
        LocalDate base = LocalDate.now(ZoneOffset.UTC).plusDays(40);

        saveReservation(other, roomType, base, base.plusDays(3), ReservationStatus.CONFIRMED, null);
        Reservation target = saveReservation(
                customer,
                roomType,
                base.plusDays(10),
                base.plusDays(12),
                ReservationStatus.CONFIRMED,
                null
        );

        authenticate(customer);
        UpdateReservationRequest request = new UpdateReservationRequest();
        request.setCheckInDate(base);
        request.setCheckOutDate(base.plusDays(3));
        request.setAdults(1);
        request.setChildren(0);
        request.setRoomQuantity(1);

        assertThatThrownBy(() -> customerReservationService.modifyReservation(target.getBookingReference(), request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Not enough rooms available");

        assertThat(reservationRepository.findByBookingReference(target.getBookingReference()).orElseThrow().getCheckInDate())
                .isEqualTo(base.plusDays(10));
    }

    @Test
    void invalidLifecycleTransitionsAreRejectedAndStatusIsPreserved() {
        User customer = customer();
        User frontDesk = staff(StaffDuty.FRONT_DESK);
        RoomType roomType = roomType(2);

        Reservation checkedIn = saveReservation(
                customer,
                roomType,
                LocalDate.now(ZoneOffset.UTC).plusDays(20),
                LocalDate.now(ZoneOffset.UTC).plusDays(22),
                ReservationStatus.CHECKED_IN,
                null
        );
        Reservation canceled = saveReservation(
                customer,
                roomType,
                LocalDate.now(ZoneOffset.UTC).plusDays(25),
                LocalDate.now(ZoneOffset.UTC).plusDays(27),
                ReservationStatus.CANCELED,
                null
        );
        Reservation checkedOut = saveReservation(
                customer,
                roomType,
                LocalDate.now(ZoneOffset.UTC).plusDays(30),
                LocalDate.now(ZoneOffset.UTC).plusDays(32),
                ReservationStatus.CHECKED_OUT,
                null
        );

        authenticate(frontDesk);
        assertThatThrownBy(() -> reservationService.cancel(checkedIn.getBookingReference()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("cannot be canceled");
        assertThatThrownBy(() -> reservationService.checkIn(canceled.getBookingReference()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Only confirmed");
        assertThatThrownBy(() -> reservationService.checkIn(checkedOut.getBookingReference()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Only confirmed");
        assertThatThrownBy(() -> reservationService.checkOut(canceled.getBookingReference()))
                .isInstanceOf(ConflictException.class);
        assertThatThrownBy(() -> reservationService.confirm(canceled.getBookingReference()))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Only pending");

        assertThat(reservationRepository.findByBookingReference(checkedIn.getBookingReference()).orElseThrow().getStatus())
                .isEqualTo(ReservationStatus.CHECKED_IN);
        assertThat(reservationRepository.findByBookingReference(canceled.getBookingReference()).orElseThrow().getStatus())
                .isEqualTo(ReservationStatus.CANCELED);
        assertThat(reservationRepository.findByBookingReference(checkedOut.getBookingReference()).orElseThrow().getStatus())
                .isEqualTo(ReservationStatus.CHECKED_OUT);
    }

    @Test
    void failedModificationRollsBackInMemoryChanges() {
        User customer = customer();
        RoomType roomType = roomType(2);
        room(roomType, RoomStatus.READY);
        LocalDate checkIn = LocalDate.now(ZoneOffset.UTC).plusDays(40);
        Reservation reservation = saveReservation(customer, roomType, checkIn, checkIn.plusDays(2),
                ReservationStatus.CONFIRMED, null);

        authenticate(customer);
        UpdateReservationRequest request = new UpdateReservationRequest();
        request.setCheckInDate(checkIn.plusDays(5));
        request.setCheckOutDate(checkIn.plusDays(8));
        request.setAdults(1);
        request.setChildren(0);
        request.setRoomQuantity(1);
        ReservationGuestRequest invalidGuest = new ReservationGuestRequest();
        invalidGuest.setFullName("Partial Update");
        invalidGuest.setEmail("partial@example.com");
        request.setGuest(invalidGuest);

        assertThatThrownBy(() -> customerReservationService.modifyReservation(reservation.getBookingReference(), request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("phone");

        Reservation reloaded = reservationRepository.findByBookingReference(reservation.getBookingReference()).orElseThrow();
        assertThat(reloaded.getCheckInDate()).isEqualTo(checkIn);
        assertThat(reloaded.getCheckOutDate()).isEqualTo(checkIn.plusDays(2));
        assertThat(reloaded.getRoomQuantity()).isEqualTo(1);
    }

    @Test
    void housekeepingStaffCanViewReservationDetails() {
        User customer = customer();
        User staff = staff(StaffDuty.HOUSEKEEPING);
        RoomType roomType = roomType(2);
        Reservation reservation = saveReservation(
                customer,
                roomType,
                LocalDate.now(ZoneOffset.UTC).plusDays(18),
                LocalDate.now(ZoneOffset.UTC).plusDays(20),
                ReservationStatus.CONFIRMED,
                null
        );

        authenticate(staff);
        var detail = reservationService.findByReference(reservation.getBookingReference());

        assertThat(detail.getBookingReference()).isEqualTo(reservation.getBookingReference());
        assertThat(detail.getCustomerId()).isEqualTo(customer.getId());
    }

    @Test
    void dirtyRoomBlocksSameDayCheckInAndAvailability() {
        User customer = customer();
        User staff = staff(StaffDuty.FRONT_DESK);
        RoomType roomType = roomType(2);
        room(roomType, RoomStatus.DIRTY);
        LocalDate checkIn = LocalDate.now(ZoneOffset.UTC);
        Reservation reservation = saveReservation(
                customer,
                roomType,
                checkIn,
                checkIn.plusDays(1),
                ReservationStatus.CONFIRMED,
                null
        );

        assertThat(availabilityService.getAvailability(roomType.getId(), checkIn, checkIn.plusDays(1))
                .getAvailableRooms()).isZero();

        authenticate(staff);
        assertThatThrownBy(() -> reservationService.checkIn(reservation.getBookingReference()))
                .isInstanceOf(ConflictException.class);
    }

    private void authenticate(User user) {
        authenticate(user, user.getRole(), user.getStaffDuty());
    }

    private void authenticate(User user, UserRole role, StaffDuty duty) {
        CustomUserDetails principal = new CustomUserDetails(user);
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_" + role.name()));
        if (role == UserRole.STAFF && duty != null) {
            authorities.add(new SimpleGrantedAuthority("DUTY_" + duty.name()));
        }
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                principal,
                null,
                authorities
        ));
    }

    private User staff(StaffDuty duty) {
        User user = new User();
        user.setFullName("Rule Test Staff");
        user.setEmail("staff-" + UUID.randomUUID() + "@example.com");
        user.setPhone("+15550000001");
        user.setPasswordHash("hash");
        user.setRole(UserRole.STAFF);
        user.setStaffDuty(duty);
        user.setEmailVerified(true);
        user.setActive(true);
        return userRepository.save(user);
    }

    private User customer() {
        User user = new User();
        user.setFullName("Rule Test Customer");
        user.setEmail("rule-" + UUID.randomUUID() + "@example.com");
        user.setPhone("+15550000000");
        user.setPasswordHash("hash");
        user.setRole(UserRole.CUSTOMER);
        user.setEmailVerified(true);
        user.setActive(true);
        return userRepository.save(user);
    }

    private RoomType roomType(int maxOccupancy) {
        RoomType roomType = new RoomType();
        roomType.setName("Rule Type " + UUID.randomUUID());
        roomType.setCategory(RoomTypeCategory.STANDARD);
        roomType.setBasePrice(new BigDecimal("100.00"));
        roomType.setMaxOccupancy(maxOccupancy);
        roomType.setActive(true);
        return roomTypeRepository.save(roomType);
    }

    private Room room(RoomType roomType, RoomStatus status) {
        Room room = new Room();
        room.setRoomType(roomType);
        room.setRoomNumber("R" + UUID.randomUUID().toString().substring(0, 8));
        room.setStatus(status);
        room.setActive(true);
        return roomRepository.save(room);
    }

    private Reservation saveReservation(
            User customer,
            RoomType roomType,
            LocalDate checkIn,
            LocalDate checkOut,
            ReservationStatus status,
            LocalDateTime pendingExpiresAt
    ) {
        Reservation reservation = new Reservation();
        reservation.setBookingReference("RS-RULE-" + UUID.randomUUID());
        reservation.setCustomer(customer);
        reservation.setRoomType(roomType);
        reservation.setCheckInDate(checkIn);
        reservation.setCheckOutDate(checkOut);
        reservation.setAdults(1);
        reservation.setChildren(0);
        reservation.setGuestCount(1);
        reservation.setRoomQuantity(1);
        reservation.setNightlyRate(new BigDecimal("100.00"));
        reservation.setNumberOfNights(2);
        reservation.setSubtotal(new BigDecimal("200.00"));
        reservation.setTaxRate(BigDecimal.ZERO);
        reservation.setTaxAmount(BigDecimal.ZERO);
        reservation.setAdditionalFees(BigDecimal.ZERO);
        reservation.setDiscountAmount(BigDecimal.ZERO);
        reservation.setTotalAmount(new BigDecimal("200.00"));
        reservation.setCurrency("USD");
        reservation.setStatus(status);
        reservation.setSource(ReservationSource.WEBSITE);
        reservation.setPendingExpiresAt(pendingExpiresAt);
        reservation.setCreatedBy(customer);
        return reservationRepository.saveAndFlush(reservation);
    }

    private CreateReservationRequest createRequest(
            Long roomTypeId,
            LocalDate checkIn,
            LocalDate checkOut,
            String idempotencyKey
    ) {
        CreateReservationRequest request = new CreateReservationRequest();
        request.setRoomTypeId(roomTypeId);
        request.setCheckInDate(checkIn);
        request.setCheckOutDate(checkOut);
        request.setAdults(1);
        request.setChildren(0);
        request.setRoomQuantity(1);
        request.setIdempotencyKey(idempotencyKey);
        ReservationGuestRequest guest = new ReservationGuestRequest();
        guest.setFullName("Rule Guest");
        guest.setEmail("rule-guest@example.com");
        guest.setPhone("+15551112222");
        request.setGuest(guest);
        return request;
    }
}
