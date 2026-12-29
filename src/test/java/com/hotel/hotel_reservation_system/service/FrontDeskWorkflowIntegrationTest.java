package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.reservation.AssignRoomRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.UpdateReservationRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.CreateReservationRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationGuestRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.AvailableRoomRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.CheckInRequest;
import com.hotel.hotel_reservation_system.dto.request.refund.CreateRefundRequest;
import com.hotel.hotel_reservation_system.dto.response.reservation.BookingCancellationResultResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskCheckInResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskCheckOutResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskReservationSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskStayResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationResponse;
import com.hotel.hotel_reservation_system.enums.PaymentMethod;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.enums.PaymentType;
import com.hotel.hotel_reservation_system.enums.RefundStatus;
import com.hotel.hotel_reservation_system.enums.ReservationSource;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.RoomStatus;
import com.hotel.hotel_reservation_system.enums.RoomTypeCategory;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.dto.response.refund.RefundResponse;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.Room;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.PaymentRepository;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.RoomRepository;
import com.hotel.hotel_reservation_system.repository.RoomStatusHistoryRepository;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
import com.hotel.hotel_reservation_system.repository.StayRepository;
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
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {
    "spring.flyway.enabled=true",
    "spring.jpa.hibernate.ddl-auto=validate",
    "spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect",
    "spring.datasource.driver-class-name=org.postgresql.Driver"
})
class FrontDeskWorkflowIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17")
        .withDatabaseName("hotel_front_desk_test")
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
    private RefundService refundService;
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
    private PaymentRepository paymentRepository;
    @Autowired
    private StayRepository stayRepository;
    @Autowired
    private RoomStatusHistoryRepository roomStatusHistoryRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void clearSecurityContext() {
        jdbcTemplate.execute("""
                truncate table notifications, reservation_status_history, room_status_history,
                                   stays, payments, reservations, rooms, room_types, users
                restart identity cascade
                """);
        SecurityContextHolder.clearContext();
    }

    @Test
    void checkInAndCheckOutManagePhysicalRoomAndVerifyBalance() {
        User customer = user("customer", UserRole.CUSTOMER, null);
        User staff = user("staff", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        Room room = room(roomType, "101", RoomStatus.READY);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Reservation reservation = reservation(customer, roomType, today, today.plusDays(1));
        Reservation other = reservation(customer, roomType, today, today.plusDays(1));
        authenticate(staff);

        assertThat(reservationService.getAssignableRooms(new AvailableRoomRequest()).getItems())
                .extracting("id").contains(room.getId());

        AssignRoomRequest assignRequest = new AssignRoomRequest();
        assignRequest.setRoomId(room.getId());
        assignRequest.setNotes("Ground floor request");
        FrontDeskStayResponse assigned = reservationService.assignRoom(reservation.getBookingReference(), assignRequest);
        assertThat(assigned.getRoom().getId()).isEqualTo(room.getId());
        assertThat(assigned.getNotes()).isEqualTo("Ground floor request");

        AssignRoomRequest duplicateRequest = new AssignRoomRequest();
        duplicateRequest.setRoomId(room.getId());
        assertThatThrownBy(() -> reservationService.assignRoom(other.getBookingReference(), duplicateRequest))
                .isInstanceOf(ConflictException.class);

        CheckInRequest checkInRequest = new CheckInRequest();
        checkInRequest.setRoomId(room.getId());
        FrontDeskCheckInResponse checkedIn = reservationService.checkIn(reservation.getBookingReference(), checkInRequest);
        assertThat(checkedIn.getReservation().getStatus()).isEqualTo(ReservationStatus.CHECKED_IN);
        assertThat(checkedIn.getStay().getActualCheckIn()).isNotNull();
        assertThat(roomRepository.findById(room.getId()).orElseThrow().getStatus()).isEqualTo(RoomStatus.OCCUPIED);
        assertThat(reservationService.getStay(reservation.getBookingReference()).getRoom().getId()).isEqualTo(room.getId());
        assertThat(reservationService.getActiveStays(new com.hotel.hotel_reservation_system.dto.request.reservation.FrontDeskArrivalDepartureRequest())
                .getItems()).extracting(FrontDeskReservationSummaryResponse::getAssignedRoomNumber).contains(room.getRoomNumber());
        assertThat(roomStatusHistoryRepository.findByRoomIdOrderByCreatedAtDesc(room.getId()))
                .anySatisfy(h -> {
                    assertThat(h.getPreviousStatus()).isEqualTo(RoomStatus.READY);
                    assertThat(h.getNewStatus()).isEqualTo(RoomStatus.OCCUPIED);
                });

        assertThatThrownBy(() -> reservationService.checkOut(reservation.getBookingReference(), null))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("Outstanding balance");

        settle(reservation, staff);

        FrontDeskCheckOutResponse checkedOut = reservationService.checkOut(reservation.getBookingReference(), null);
        assertThat(checkedOut.getReservation().getStatus()).isEqualTo(ReservationStatus.CHECKED_OUT);
        assertThat(checkedOut.getBalance().isFullyPaid()).isTrue();
        assertThat(checkedOut.getStay().getActualCheckOut()).isNotNull();
        assertThat(roomRepository.findById(room.getId()).orElseThrow().getStatus()).isEqualTo(RoomStatus.DIRTY);
        assertThat(stayRepository.findByReservationId(reservation.getId()).orElseThrow().getCheckedOutBy().getId())
                .isEqualTo(staff.getId());
        assertThat(reservationService.getAssignableRooms(new AvailableRoomRequest()).getItems()).isEmpty();
    }

    @Test
    void checkInRejectsRoomOfDifferentType() {
        User customer = user("customer", UserRole.CUSTOMER, null);
        User staff = user("staff", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        RoomType otherType = roomType();
        Room otherRoom = room(otherType, "201", RoomStatus.READY);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Reservation reservation = reservation(customer, roomType, today, today.plusDays(1));
        authenticate(staff);

        CheckInRequest request = new CheckInRequest();
        request.setRoomId(otherRoom.getId());

        assertThatThrownBy(() -> reservationService.checkIn(reservation.getBookingReference(), request))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("room type");
        assertThat(reservation.getStatus()).isEqualTo(ReservationStatus.CONFIRMED);
        assertThat(roomRepository.findById(otherRoom.getId()).orElseThrow().getStatus()).isEqualTo(RoomStatus.READY);
    }

    @Test
    void staffCreatesReservationForNewGuestWithFrontDeskSourceAndReducedAvailability() {
        User staff = user("staff", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        room(roomType, "301", RoomStatus.READY);
        LocalDate checkIn = LocalDate.now(ZoneOffset.UTC).plusDays(5);
        LocalDate checkOut = checkIn.plusDays(2);
        authenticate(staff);

        CreateReservationRequest request = new CreateReservationRequest();
        request.setRoomTypeId(roomType.getId());
        request.setCheckInDate(checkIn);
        request.setCheckOutDate(checkOut);
        request.setAdults(2);
        request.setChildren(0);
        request.setRoomQuantity(1);
        request.setIdempotencyKey(UUID.randomUUID().toString());
        ReservationGuestRequest guest = new ReservationGuestRequest();
        guest.setFullName("Walk In Guest");
        guest.setEmail("walkin." + UUID.randomUUID() + "@example.com");
        guest.setPhone("+85512345678");
        request.setGuest(guest);

        assertThat(availabilityService.getAvailability(roomType.getId(), checkIn, checkOut).getAvailableRooms())
                .isEqualTo(1);

        ReservationResponse created = reservationService.createForStaff(request);
        assertThat(created.getBookingReference()).startsWith("RS-");

        Reservation saved = reservationRepository.findByBookingReference(created.getBookingReference()).orElseThrow();
        assertThat(saved.getSource()).isEqualTo(ReservationSource.FRONT_DESK);
        assertThat(saved.getCreatedBy().getId()).isEqualTo(staff.getId());
        assertThat(saved.getStatus()).isEqualTo(ReservationStatus.PENDING);

        User customer = userRepository.findByEmailIgnoreCase(guest.getEmail()).orElseThrow();
        assertThat(customer.getRole()).isEqualTo(UserRole.CUSTOMER);
        assertThat(customer.isActive()).isTrue();
        assertThat(customer.isEmailVerified()).isFalse();

        assertThat(availabilityService.getAvailability(roomType.getId(), checkIn, checkOut).getAvailableRooms())
                .isZero();

        ReservationResponse duplicate = reservationService.createForStaff(request);
        assertThat(duplicate.getBookingReference()).isEqualTo(created.getBookingReference());
        assertThat(reservationRepository.count()).isEqualTo(1);
    }

    @Test
    void staffCannotBookWithStaffEmailAsGuest() {
        User staff = user("staff", UserRole.STAFF, StaffDuty.FRONT_DESK);
        User otherStaff = user("otherstaff", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        authenticate(staff);

        CreateReservationRequest request = new CreateReservationRequest();
        request.setRoomTypeId(roomType.getId());
        request.setCheckInDate(LocalDate.now(ZoneOffset.UTC).plusDays(6));
        request.setCheckOutDate(LocalDate.now(ZoneOffset.UTC).plusDays(8));
        request.setAdults(1);
        request.setRoomQuantity(1);
        ReservationGuestRequest guest = new ReservationGuestRequest();
        guest.setFullName("Staff Person");
        guest.setEmail(otherStaff.getEmail());
        guest.setPhone("+85512345678");
        request.setGuest(guest);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> reservationService.createForStaff(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("staff or admin");
        assertThat(reservationRepository.count()).isZero();
    }

    @Test
    void assignedRoomIsReleasedWhenStaffCancelsReservation() {
        User customer = user("customer", UserRole.CUSTOMER, null);
        User staff = user("staff", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        Room room = room(roomType, "201", RoomStatus.READY);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Reservation first = reservation(customer, roomType, today.plusDays(1), today.plusDays(3));
        Reservation second = reservation(customer, roomType, today.plusDays(5), today.plusDays(7));
        authenticate(staff);

        AssignRoomRequest assignRequest = new AssignRoomRequest();
        assignRequest.setRoomId(room.getId());
        reservationService.assignRoom(first.getBookingReference(), assignRequest);
        assertThat(stayRepository.existsByRoomIdAndActualCheckOutIsNull(room.getId())).isTrue();
        assertThat(reservationService.getAssignableRooms(new AvailableRoomRequest()).getItems()).isEmpty();

        reservationService.cancel(first.getBookingReference());

        assertThat(stayRepository.existsByRoomIdAndActualCheckOutIsNull(room.getId())).isFalse();
        assertThat(reservationService.getAssignableRooms(new AvailableRoomRequest()).getItems())
                .extracting("id")
                .contains(room.getId());

        AssignRoomRequest reassignRequest = new AssignRoomRequest();
        reassignRequest.setRoomId(room.getId());
        FrontDeskStayResponse reassigned = reservationService.assignRoom(second.getBookingReference(), reassignRequest);
        assertThat(reassigned.getRoom().getId()).isEqualTo(room.getId());
    }

    @Test
    void assignedRoomIsReleasedWhenCustomerCancelsReservation() {
        User customer = user("customer", UserRole.CUSTOMER, null);
        User staff = user("staff", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        Room room = room(roomType, "202", RoomStatus.READY);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Reservation reservation = reservation(customer, roomType, today.plusDays(2), today.plusDays(4));
        authenticate(staff);

        AssignRoomRequest assignRequest = new AssignRoomRequest();
        assignRequest.setRoomId(room.getId());
        reservationService.assignRoom(reservation.getBookingReference(), assignRequest);
        assertThat(stayRepository.existsByRoomIdAndActualCheckOutIsNull(room.getId())).isTrue();

        authenticate(customer);
        BookingCancellationResultResponse result =
                customerReservationService.cancelMyReservation(reservation.getBookingReference(), null);

        assertThat(result.getStatus()).isEqualTo(ReservationStatus.CANCELED);
        assertThat(stayRepository.existsByRoomIdAndActualCheckOutIsNull(room.getId())).isFalse();

        authenticate(staff);
        assertThat(reservationService.getAssignableRooms(new AvailableRoomRequest()).getItems())
                .extracting("id")
                .contains(room.getId());
    }

    @Test
    void checkInRejectsMultiRoomReservation() {
        User customer = user("customer", UserRole.CUSTOMER, null);
        User staff = user("staff", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        room(roomType, "301", RoomStatus.READY);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Reservation reservation = reservation(customer, roomType, today, today.plusDays(1));
        reservation.setRoomQuantity(2);
        reservationRepository.saveAndFlush(reservation);
        authenticate(staff);

        assertThatThrownBy(() -> reservationService.checkIn(reservation.getBookingReference(), null))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("one room per reservation");
        assertThat(reservationRepository.findByBookingReference(reservation.getBookingReference()).orElseThrow().getStatus())
                .isEqualTo(ReservationStatus.CONFIRMED);
    }

    @Test
    void assignmentRecordsAssignedStaffAndTimestamp() {
        User customer = user("customer", UserRole.CUSTOMER, null);
        User staff = user("staff", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        Room room = room(roomType, "302", RoomStatus.READY);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Reservation reservation = reservation(customer, roomType, today.plusDays(1), today.plusDays(3));
        authenticate(staff);

        AssignRoomRequest assignRequest = new AssignRoomRequest();
        assignRequest.setRoomId(room.getId());
        FrontDeskStayResponse assigned = reservationService.assignRoom(reservation.getBookingReference(), assignRequest);

        assertThat(assigned.getAssignedById()).isEqualTo(staff.getId());
        assertThat(assigned.getAssignedAt()).isNotNull();

        var stay = stayRepository.findByReservationId(reservation.getId()).orElseThrow();
        assertThat(stay.getAssignedBy().getId()).isEqualTo(staff.getId());
        assertThat(stay.getAssignedAt()).isNotNull();
    }

    @Test
    void autoAssignPicksLowestRoomNumberDeterministically() {
        User customer = user("customer", UserRole.CUSTOMER, null);
        User staff = user("staff", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        room(roomType, "902", RoomStatus.READY);
        room(roomType, "901", RoomStatus.READY);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Reservation reservation = reservation(customer, roomType, today, today.plusDays(1));
        authenticate(staff);

        FrontDeskCheckInResponse checkedIn = reservationService.checkIn(reservation.getBookingReference(), null);

        assertThat(checkedIn.getReservation().getStatus()).isEqualTo(ReservationStatus.CHECKED_IN);
        assertThat(checkedIn.getStay().getRoom().getRoomNumber()).startsWith("901");
        assertThat(checkedIn.getStay().getAssignedById()).isEqualTo(staff.getId());
    }

    @Test
    void modificationChangingRoomTypeReleasesAssignedStay() {
        User customer = user("customer", UserRole.CUSTOMER, null);
        User staff = user("staff", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType typeA = roomType();
        RoomType typeB = roomType();
        Room roomA = room(typeA, "501", RoomStatus.READY);
        room(typeB, "502", RoomStatus.READY);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Reservation reservation = reservation(customer, typeA, today.plusDays(1), today.plusDays(3));
        authenticate(staff);

        AssignRoomRequest assignRequest = new AssignRoomRequest();
        assignRequest.setRoomId(roomA.getId());
        reservationService.assignRoom(reservation.getBookingReference(), assignRequest);
        assertThat(stayRepository.existsByRoomIdAndActualCheckOutIsNull(roomA.getId())).isTrue();

        authenticate(customer);
        UpdateReservationRequest update = new UpdateReservationRequest();
        update.setCheckInDate(today.plusDays(5));
        update.setCheckOutDate(today.plusDays(7));
        update.setAdults(1);
        update.setChildren(0);
        update.setRoomQuantity(1);
        update.setRoomTypeId(typeB.getId());
        customerReservationService.modifyReservation(reservation.getBookingReference(), update);

        assertThat(reservationRepository.findByBookingReference(reservation.getBookingReference()).orElseThrow()
                .getRoomType().getId()).isEqualTo(typeB.getId());
        assertThat(stayRepository.existsByRoomIdAndActualCheckOutIsNull(roomA.getId())).isFalse();

        authenticate(staff);
        assertThat(reservationService.getAssignableRooms(new AvailableRoomRequest()).getItems())
                .extracting("id")
                .contains(roomA.getId());
    }

    @Test
    void modificationKeepingRoomTypePreservesAssignedStay() {
        User customer = user("customer", UserRole.CUSTOMER, null);
        User staff = user("staff", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        Room room = room(roomType, "503", RoomStatus.READY);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Reservation reservation = reservation(customer, roomType, today.plusDays(1), today.plusDays(3));
        authenticate(staff);

        AssignRoomRequest assignRequest = new AssignRoomRequest();
        assignRequest.setRoomId(room.getId());
        reservationService.assignRoom(reservation.getBookingReference(), assignRequest);

        authenticate(customer);
        UpdateReservationRequest update = new UpdateReservationRequest();
        update.setCheckInDate(today.plusDays(5));
        update.setCheckOutDate(today.plusDays(7));
        update.setAdults(1);
        update.setChildren(0);
        update.setRoomQuantity(1);
        customerReservationService.modifyReservation(reservation.getBookingReference(), update);

        assertThat(stayRepository.existsByRoomIdAndActualCheckOutIsNull(room.getId())).isTrue();

        authenticate(staff);
        assertThat(reservationService.getStay(reservation.getBookingReference()).getRoom().getId())
                .isEqualTo(room.getId());
    }

    @Test
    void modificationIncreasingRoomQuantityReleasesAssignedStay() {
        User customer = user("customer", UserRole.CUSTOMER, null);
        User staff = user("staff", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        Room room = room(roomType, "505", RoomStatus.READY);
        room(roomType, "506", RoomStatus.READY);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Reservation reservation = reservation(customer, roomType, today.plusDays(1), today.plusDays(3));
        authenticate(staff);

        AssignRoomRequest assignRequest = new AssignRoomRequest();
        assignRequest.setRoomId(room.getId());
        reservationService.assignRoom(reservation.getBookingReference(), assignRequest);
        assertThat(stayRepository.existsByRoomIdAndActualCheckOutIsNull(room.getId())).isTrue();

        authenticate(customer);
        UpdateReservationRequest update = new UpdateReservationRequest();
        update.setCheckInDate(today.plusDays(1));
        update.setCheckOutDate(today.plusDays(3));
        update.setAdults(2);
        update.setChildren(0);
        update.setRoomQuantity(2);
        customerReservationService.modifyReservation(reservation.getBookingReference(), update);

        assertThat(stayRepository.existsByRoomIdAndActualCheckOutIsNull(room.getId())).isFalse();
    }

    @Test
    void cancellationWithPaymentAllowsRefundCoordination() {
        User customer = user("customer", UserRole.CUSTOMER, null);
        User staff = user("staff", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        room(roomType, "504", RoomStatus.READY);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Reservation reservation = reservation(customer, roomType, today.plusDays(1), today.plusDays(3));
        authenticate(staff);
        settle(reservation, staff);

        reservationService.cancel(reservation.getBookingReference());
        assertThat(reservationRepository.findByBookingReference(reservation.getBookingReference()).orElseThrow().getStatus())
                .isEqualTo(ReservationStatus.CANCELED);

        Payment payment = paymentRepository.findByReservationIdOrderByCreatedAtDesc(reservation.getId()).get(0);
        authenticate(customer);
        CreateRefundRequest refundRequest = new CreateRefundRequest();
        refundRequest.setBookingReference(reservation.getBookingReference());
        refundRequest.setPaymentId(payment.getId());
        refundRequest.setAmount(reservation.getTotalAmount());
        refundRequest.setReason("Canceled by customer");
        refundRequest.setRequestKey(UUID.randomUUID().toString());

        RefundResponse refund = refundService.submit(refundRequest);

        assertThat(refund.getRefundStatus()).isEqualTo(RefundStatus.PENDING);
        assertThat(refund.getAmount()).isEqualByComparingTo(reservation.getTotalAmount());
    }

    @Test
    void sequentialOverlappingAssignmentConflicts() {
        User customer = user("customer", UserRole.CUSTOMER, null);
        User staff = user("staff", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        Room room = room(roomType, "602", RoomStatus.READY);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Reservation first = reservation(customer, roomType, today.plusDays(1), today.plusDays(3));
        Reservation second = reservation(customer, roomType, today.plusDays(2), today.plusDays(4));
        authenticate(staff);

        AssignRoomRequest request = new AssignRoomRequest();
        request.setRoomId(room.getId());
        reservationService.assignRoom(first.getBookingReference(), request);

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> reservationService.assignRoom(second.getBookingReference(), request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("already assigned");
        assertThat(stayRepository.count()).isEqualTo(1);
    }

    @Test
    void concurrentRoomAssignmentAllowsOnlyOneWinner() throws Exception {
        User customer = user("customer", UserRole.CUSTOMER, null);
        User staff = user("staff", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        Room room = room(roomType, "601", RoomStatus.READY);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Reservation first = reservation(customer, roomType, today.plusDays(1), today.plusDays(3));
        Reservation second = reservation(customer, roomType, today.plusDays(2), today.plusDays(4));
        authenticate(staff);

        CountDownLatch start = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<FrontDeskStayResponse> firstAssign = executor.submit(() -> {
                authenticate(staff);
                start.await();
                AssignRoomRequest request = new AssignRoomRequest();
                request.setRoomId(room.getId());
                return reservationService.assignRoom(first.getBookingReference(), request);
            });
            Future<FrontDeskStayResponse> secondAssign = executor.submit(() -> {
                authenticate(staff);
                start.await();
                AssignRoomRequest request = new AssignRoomRequest();
                request.setRoomId(room.getId());
                return reservationService.assignRoom(second.getBookingReference(), request);
            });
            start.countDown();

            int successes = 0;
            int conflicts = 0;
            for (Future<FrontDeskStayResponse> future : List.of(firstAssign, secondAssign)) {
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
            assertThat(stayRepository.count()).isEqualTo(1);
            assertThat(stayRepository.existsByRoomIdAndActualCheckOutIsNull(room.getId())).isTrue();
        } finally {
            executor.shutdownNow();
        }
    }

    private void settle(Reservation reservation, User staff) {
        Payment payment = new Payment();
        payment.setReservation(reservation);
        payment.setPaymentType(PaymentType.BALANCE);
        payment.setPaymentMethod(PaymentMethod.CASH);
        payment.setPaymentStatus(PaymentStatus.SUCCESSFUL);
        payment.setAmount(reservation.getTotalAmount());
        payment.setCurrency(reservation.getCurrency());
        payment.setReceiptNumber("RCPT-" + UUID.randomUUID());
        payment.setRecordedBy(staff);
        payment.setVerifiedBy(staff);
        payment.setPaidAt(LocalDateTime.now(ZoneOffset.UTC));
        paymentRepository.saveAndFlush(payment);
    }

    private void authenticate(User user) {
        CustomUserDetails principal = new CustomUserDetails(user);
        List<SimpleGrantedAuthority> authorities = new java.util.ArrayList<>(List.of(
                new SimpleGrantedAuthority("ROLE_" + user.getRole().name())
        ));
        if (user.getStaffDuty() != null) {
            authorities.add(new SimpleGrantedAuthority("DUTY_" + user.getStaffDuty().name()));
        }
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, authorities));
    }

    private User user(String prefix, UserRole role, StaffDuty duty) {
        User user = new User();
        user.setFullName(prefix);
        user.setEmail(prefix + "-" + UUID.randomUUID() + "@example.com");
        user.setPhone("+85512345678");
        user.setPasswordHash("encoded");
        user.setRole(role);
        user.setStaffDuty(duty);
        user.setActive(true);
        user.setEmailVerified(true);
        return userRepository.save(user);
    }

    private RoomType roomType() {
        RoomType roomType = new RoomType();
        roomType.setName("Front Desk Type " + UUID.randomUUID());
        roomType.setCategory(RoomTypeCategory.STANDARD);
        roomType.setBasePrice(new BigDecimal("100.00"));
        roomType.setMaxOccupancy(2);
        roomType.setActive(true);
        return roomTypeRepository.save(roomType);
    }

    private Room room(RoomType roomType, String number, RoomStatus status) {
        Room room = new Room();
        room.setRoomType(roomType);
        room.setRoomNumber(number + "-" + UUID.randomUUID().toString().substring(0, 6));
        room.setStatus(status);
        room.setActive(true);
        return roomRepository.save(room);
    }

    private Reservation reservation(User customer, RoomType roomType, LocalDate checkIn, LocalDate checkOut) {
        Reservation reservation = new Reservation();
        reservation.setBookingReference("RS-FD-" + UUID.randomUUID());
        reservation.setCustomer(customer);
        reservation.setRoomType(roomType);
        reservation.setCheckInDate(checkIn);
        reservation.setCheckOutDate(checkOut);
        reservation.setAdults(1);
        reservation.setChildren(0);
        reservation.setGuestCount(1);
        reservation.setRoomQuantity(1);
        reservation.setNightlyRate(new BigDecimal("100.00"));
        reservation.setNumberOfNights(1);
        reservation.setSubtotal(new BigDecimal("100.00"));
        reservation.setTaxRate(BigDecimal.ZERO);
        reservation.setTaxAmount(BigDecimal.ZERO);
        reservation.setAdditionalFees(BigDecimal.ZERO);
        reservation.setDiscountAmount(BigDecimal.ZERO);
        reservation.setTotalAmount(new BigDecimal("100.00"));
        reservation.setCurrency("USD");
        reservation.setStatus(ReservationStatus.CONFIRMED);
        reservation.setSource(ReservationSource.WEBSITE);
        reservation.setCreatedBy(customer);
        return reservationRepository.saveAndFlush(reservation);
    }
}
