package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.housekeeping.AssignCleaningTaskRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.AssignRoomRequest;
import com.hotel.hotel_reservation_system.dto.response.housekeeping.CleaningTaskResponse;
import com.hotel.hotel_reservation_system.enums.CleaningTaskStatus;
import com.hotel.hotel_reservation_system.enums.PaymentMethod;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.enums.PaymentType;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.RoomStatus;
import com.hotel.hotel_reservation_system.enums.RoomTypeCategory;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.Room;
import com.hotel.hotel_reservation_system.model.RoomStatusHistory;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.CleaningTaskRepository;
import com.hotel.hotel_reservation_system.repository.PaymentRepository;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.RoomRepository;
import com.hotel.hotel_reservation_system.repository.RoomStatusHistoryRepository;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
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
class RoomCleaningStatusIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17")
        .withDatabaseName("hotel_room_status_test")
        .withUsername("test")
        .withPassword("test");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private RoomService roomService;
    @Autowired
    private CleaningTaskService cleaningTaskService;
    @Autowired
    private ReservationService reservationService;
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
    private CleaningTaskRepository cleaningTaskRepository;
    @Autowired
    private RoomStatusHistoryRepository roomStatusHistoryRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void clearSecurityContext() {
        jdbcTemplate.execute("""
                truncate table notifications, reservation_status_history, room_status_history,
                                   stays, payments, reservations, cleaning_tasks, rooms, room_types, users
                restart identity cascade
                """);
        SecurityContextHolder.clearContext();
    }

    @Test
    void cleaningWorkflowEndToEndFromCheckoutToReady() {
        User customer = user("customer", UserRole.CUSTOMER, null);
        User frontDesk = user("frontdesk", UserRole.STAFF, StaffDuty.FRONT_DESK);
        User housekeeper = user("housekeeper", UserRole.STAFF, StaffDuty.HOUSEKEEPING);
        RoomType roomType = roomType();
        Room room = room(roomType, "RC-101", RoomStatus.READY);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Reservation reservation = reservation(customer, roomType, today, today.plusDays(1));

        authenticate(frontDesk);
        AssignRoomRequest assign = new AssignRoomRequest();
        assign.setRoomId(room.getId());
        reservationService.assignRoom(reservation.getBookingReference(), assign);
        reservationService.checkIn(reservation.getBookingReference(), null);
        settle(reservation, frontDesk);
        reservationService.checkOut(reservation.getBookingReference(), null);

        assertThat(roomRepository.findById(room.getId()).orElseThrow().getStatus())
                .isEqualTo(RoomStatus.DIRTY);
        var openTasks = cleaningTaskRepository.findOpenTasksByRoomIds(
                List.of(room.getId()),
                List.of(CleaningTaskStatus.PENDING, CleaningTaskStatus.ASSIGNED, CleaningTaskStatus.IN_PROGRESS));
        assertThat(openTasks).hasSize(1);
        Long taskId = openTasks.get(0).getId();

        AssignCleaningTaskRequest assignTask = new AssignCleaningTaskRequest();
        assignTask.setStaffUserId(housekeeper.getId());
        CleaningTaskResponse assigned = cleaningTaskService.assign(taskId, assignTask);
        assertThat(assigned.getStatus()).isEqualTo(CleaningTaskStatus.ASSIGNED);

        authenticate(housekeeper);
        cleaningTaskService.start(taskId);
        assertThat(roomRepository.findById(room.getId()).orElseThrow().getStatus())
                .isEqualTo(RoomStatus.CLEANING);

        cleaningTaskService.complete(taskId);
        Room finished = roomRepository.findById(room.getId()).orElseThrow();
        assertThat(finished.getStatus()).isEqualTo(RoomStatus.READY);

        authenticate(frontDesk);
        assertThat(reservationService.getAssignableRooms(
                new com.hotel.hotel_reservation_system.dto.request.reservation.AvailableRoomRequest()).getItems())
                .extracting("id")
                .contains(room.getId());

        List<RoomStatusHistory> history = roomStatusHistoryRepository
                .findByRoomIdOrderByCreatedAtDesc(room.getId());
        assertThat(history).extracting(RoomStatusHistory::getNewStatus)
                .contains(RoomStatus.DIRTY, RoomStatus.CLEANING, RoomStatus.READY);
    }

    @Test
    void dirtyRoomCannotBeMarkedReadyManually() {
        User housekeeper = user("housekeeper", UserRole.STAFF, StaffDuty.HOUSEKEEPING);
        RoomType roomType = roomType();
        Room room = room(roomType, "RC-102", RoomStatus.DIRTY);
        authenticate(housekeeper);

        assertThatThrownBy(() -> roomService.updateStatus(room.getId(), RoomStatus.READY, "skip cleaning"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("DIRTY to READY");
        assertThat(roomRepository.findById(room.getId()).orElseThrow().getStatus())
                .isEqualTo(RoomStatus.DIRTY);
    }

    @Test
    void activeStayBlocksManualStatusChange() {
        User customer = user("customer", UserRole.CUSTOMER, null);
        User frontDesk = user("frontdesk", UserRole.STAFF, StaffDuty.FRONT_DESK);
        User housekeeper = user("housekeeper", UserRole.STAFF, StaffDuty.HOUSEKEEPING);
        RoomType roomType = roomType();
        Room room = room(roomType, "RC-103", RoomStatus.READY);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Reservation reservation = reservation(customer, roomType, today, today.plusDays(1));

        authenticate(frontDesk);
        AssignRoomRequest assign = new AssignRoomRequest();
        assign.setRoomId(room.getId());
        reservationService.assignRoom(reservation.getBookingReference(), assign);
        reservationService.checkIn(reservation.getBookingReference(), null);

        authenticate(housekeeper);
        assertThatThrownBy(() -> roomService.updateStatus(room.getId(), RoomStatus.CLEANING, "stayover"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("active stay");
        assertThat(roomRepository.findById(room.getId()).orElseThrow().getStatus())
                .isEqualTo(RoomStatus.OCCUPIED);

        assertThatThrownBy(() -> roomService.updateStatus(room.getId(), RoomStatus.READY, "arbitrary ready"))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("active stay");
    }

    @Test
    void maintenanceRoomCannotGetCleaningTask() {
        User frontDesk = user("frontdesk", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        Room room = room(roomType, "RC-104", RoomStatus.MAINTENANCE);
        authenticate(frontDesk);

        var request = new com.hotel.hotel_reservation_system.dto.request.housekeeping.CreateCleaningTaskRequest();
        request.setRoomId(room.getId());
        assertThatThrownBy(() -> cleaningTaskService.create(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("DIRTY");
    }

    @Test
    void roomStatusHistoryRecordsActors() {
        User housekeeper = user("housekeeper", UserRole.STAFF, StaffDuty.HOUSEKEEPING);
        User frontDesk = user("frontdesk", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        Room room = room(roomType, "RC-105", RoomStatus.DIRTY);
        authenticate(frontDesk);

        var create = new com.hotel.hotel_reservation_system.dto.request.housekeeping.CreateCleaningTaskRequest();
        create.setRoomId(room.getId());
        CleaningTaskResponse task = cleaningTaskService.create(create);
        AssignCleaningTaskRequest assignTask = new AssignCleaningTaskRequest();
        assignTask.setStaffUserId(housekeeper.getId());
        task = cleaningTaskService.assign(task.getId(), assignTask);
        final Long taskId = task.getId();

        authenticate(housekeeper);
        cleaningTaskService.start(taskId);
        cleaningTaskService.complete(taskId);

        List<RoomStatusHistory> history = roomStatusHistoryRepository
                .findByRoomIdOrderByCreatedAtDesc(room.getId());
        assertThat(history).hasSize(2);
        assertThat(history).extracting(RoomStatusHistory::getPreviousStatus)
                .containsExactly(RoomStatus.CLEANING, RoomStatus.DIRTY);
        assertThat(history).allSatisfy(h -> assertThat(h.getChangedBy().getId()).isEqualTo(housekeeper.getId()));
        assertThat(history).extracting(RoomStatusHistory::getReason)
                .allMatch(r -> r != null && r.contains("Cleaning task #"));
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
        roomType.setName("Room Status Type " + UUID.randomUUID());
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
        reservation.setBookingReference("RS-RC-" + UUID.randomUUID());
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
        reservation.setSource(com.hotel.hotel_reservation_system.enums.ReservationSource.WEBSITE);
        reservation.setCreatedBy(customer);
        return reservationRepository.saveAndFlush(reservation);
    }
}
