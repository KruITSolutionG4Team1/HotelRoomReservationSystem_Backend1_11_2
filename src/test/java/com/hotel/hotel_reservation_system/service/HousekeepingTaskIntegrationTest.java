package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.housekeeping.AssignCleaningTaskRequest;
import com.hotel.hotel_reservation_system.dto.request.housekeeping.CreateCleaningTaskRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.AssignRoomRequest;
import com.hotel.hotel_reservation_system.dto.response.housekeeping.CleaningTaskResponse;
import com.hotel.hotel_reservation_system.dto.response.housekeeping.RoomToCleanResponse;
import com.hotel.hotel_reservation_system.enums.CleaningTaskStatus;
import com.hotel.hotel_reservation_system.enums.PaymentMethod;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.enums.PaymentType;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.RoomStatus;
import com.hotel.hotel_reservation_system.enums.RoomTypeCategory;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.Room;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.CleaningTaskRepository;
import com.hotel.hotel_reservation_system.repository.PaymentRepository;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.RoomRepository;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import com.hotel.hotel_reservation_system.exception.ForbiddenException;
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
class HousekeepingTaskIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17")
        .withDatabaseName("hotel_housekeeping_test")
        .withUsername("test")
        .withPassword("test");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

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
    private org.springframework.jdbc.core.JdbcTemplate jdbcTemplate;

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
    void checkOutAutoCreatesPendingCleaningTask() {
        User customer = user("customer", UserRole.CUSTOMER, null);
        User frontDesk = user("frontdesk", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        Room room = room(roomType, "HK-101", RoomStatus.READY);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Reservation reservation = reservation(customer, roomType, today, today.plusDays(1));

        authenticate(frontDesk);
        AssignRoomRequest assign = new AssignRoomRequest();
        assign.setRoomId(room.getId());
        reservationService.assignRoom(reservation.getBookingReference(), assign);
        reservationService.checkIn(reservation.getBookingReference(), null);
        settle(reservation, frontDesk);
        reservationService.checkOut(reservation.getBookingReference(), null);

        Room reloaded = roomRepository.findById(room.getId()).orElseThrow();
        assertThat(reloaded.getStatus()).isEqualTo(RoomStatus.DIRTY);

        var task = cleaningTaskRepository.findFirstByRoomIdAndStatusInOrderByIdDesc(
                room.getId(), List.of(CleaningTaskStatus.PENDING, CleaningTaskStatus.ASSIGNED,
                        CleaningTaskStatus.IN_PROGRESS)).orElseThrow();
        assertThat(task.getStatus()).isEqualTo(CleaningTaskStatus.PENDING);
        assertThat(task.getCreatedBy().getId()).isEqualTo(frontDesk.getId());
    }

    @Test
    void createTaskRequiresDirtyRoom() {
        User frontDesk = user("frontdesk", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        Room room = room(roomType, "HK-102", RoomStatus.READY);
        authenticate(frontDesk);

        CreateCleaningTaskRequest request = new CreateCleaningTaskRequest();
        request.setRoomId(room.getId());

        assertThatThrownBy(() -> cleaningTaskService.create(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("DIRTY");
    }

    @Test
    void duplicateOpenTaskRejected() {
        User frontDesk = user("frontdesk", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        Room room = room(roomType, "HK-103", RoomStatus.DIRTY);
        authenticate(frontDesk);

        CreateCleaningTaskRequest request = new CreateCleaningTaskRequest();
        request.setRoomId(room.getId());
        cleaningTaskService.create(request);

        assertThatThrownBy(() -> cleaningTaskService.create(request))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("open cleaning task");
    }

    @Test
    void assignTaskToHousekeepingStaff() {
        User frontDesk = user("frontdesk", UserRole.STAFF, StaffDuty.FRONT_DESK);
        User housekeeper = user("housekeeper", UserRole.STAFF, StaffDuty.HOUSEKEEPING);
        RoomType roomType = roomType();
        Room room = room(roomType, "HK-104", RoomStatus.DIRTY);
        authenticate(frontDesk);

        CleaningTaskResponse task = cleaningTaskService.create(requestFor(room));
        AssignCleaningTaskRequest assign = new AssignCleaningTaskRequest();
        assign.setStaffUserId(housekeeper.getId());

        CleaningTaskResponse assigned = cleaningTaskService.assign(task.getId(), assign);

        assertThat(assigned.getStatus()).isEqualTo(CleaningTaskStatus.ASSIGNED);
        assertThat(assigned.getAssignedToUserId()).isEqualTo(housekeeper.getId());
        assertThat(assigned.getAssignedToName()).isEqualTo(housekeeper.getFullName());
        assertThat(assigned.getAssignedAt()).isNotNull();
    }

    @Test
    void assignToNonHousekeepingRejected() {
        User frontDesk = user("frontdesk", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        Room room = room(roomType, "HK-105", RoomStatus.DIRTY);
        authenticate(frontDesk);

        CleaningTaskResponse task = cleaningTaskService.create(requestFor(room));
        AssignCleaningTaskRequest assign = new AssignCleaningTaskRequest();
        assign.setStaffUserId(frontDesk.getId());

        assertThatThrownBy(() -> cleaningTaskService.assign(task.getId(), assign))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("housekeeping");
    }

    @Test
    void housekeepingStartsAndCompletesAssignedTask() {
        User frontDesk = user("frontdesk", UserRole.STAFF, StaffDuty.FRONT_DESK);
        User housekeeper = user("housekeeper", UserRole.STAFF, StaffDuty.HOUSEKEEPING);
        RoomType roomType = roomType();
        Room room = room(roomType, "HK-106", RoomStatus.DIRTY);
        authenticate(frontDesk);
        CleaningTaskResponse task = cleaningTaskService.create(requestFor(room));
        AssignCleaningTaskRequest assign = new AssignCleaningTaskRequest();
        assign.setStaffUserId(housekeeper.getId());
        task = cleaningTaskService.assign(task.getId(), assign);
        final Long taskId = task.getId();

        authenticate(housekeeper);
        CleaningTaskResponse started = cleaningTaskService.start(taskId);
        assertThat(started.getStatus()).isEqualTo(CleaningTaskStatus.IN_PROGRESS);
        assertThat(started.getStartedByUserId()).isEqualTo(housekeeper.getId());
        assertThat(started.getStartedAt()).isNotNull();

        CleaningTaskResponse completed = cleaningTaskService.complete(taskId);
        assertThat(completed.getStatus()).isEqualTo(CleaningTaskStatus.COMPLETED);
        assertThat(completed.getCompletedByUserId()).isEqualTo(housekeeper.getId());
        assertThat(completed.getCompletedAt()).isNotNull();

        assertThatThrownBy(() -> cleaningTaskService.complete(taskId))
                .isInstanceOf(ConflictException.class);
    }

    @Test
    void startTaskAssignedToSomeoneElseRejected() {
        User frontDesk = user("frontdesk", UserRole.STAFF, StaffDuty.FRONT_DESK);
        User housekeeperA = user("hk-a", UserRole.STAFF, StaffDuty.HOUSEKEEPING);
        User housekeeperB = user("hk-b", UserRole.STAFF, StaffDuty.HOUSEKEEPING);
        RoomType roomType = roomType();
        Room room = room(roomType, "HK-107", RoomStatus.DIRTY);
        authenticate(frontDesk);
        CleaningTaskResponse task = cleaningTaskService.create(requestFor(room));
        AssignCleaningTaskRequest assign = new AssignCleaningTaskRequest();
        assign.setStaffUserId(housekeeperA.getId());
        task = cleaningTaskService.assign(task.getId(), assign);
        final Long assignedTaskId = task.getId();

        authenticate(housekeeperB);
        assertThatThrownBy(() -> cleaningTaskService.start(assignedTaskId))
                .isInstanceOf(ConflictException.class)
                .hasMessageContaining("not assigned to you");
    }

    @Test
    void roomsToCleanListsDirtyRoomsOnly() {
        User frontDesk = user("frontdesk", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        Room dirty = room(roomType, "HK-108", RoomStatus.DIRTY);
        room(roomType, "HK-109", RoomStatus.READY);
        room(roomType, "HK-110", RoomStatus.MAINTENANCE);
        authenticate(frontDesk);

        var rooms = cleaningTaskService.getRoomsToClean(org.springframework.data.domain.PageRequest.of(0, 50));

        assertThat(rooms.getItems()).extracting(RoomToCleanResponse::getRoomId).contains(dirty.getId());
        assertThat(rooms.getItems()).noneMatch(r -> r.getRoomNumber().startsWith("HK-109"));
        assertThat(rooms.getItems()).noneMatch(r -> r.getRoomNumber().startsWith("HK-110"));
        assertThat(rooms.getItems()).allSatisfy(r -> assertThat(r.getRoomStatus()).isEqualTo(RoomStatus.DIRTY));
    }

    @Test
    void roomsToCleanIncludesOpenTaskInfo() {
        User frontDesk = user("frontdesk", UserRole.STAFF, StaffDuty.FRONT_DESK);
        User housekeeper = user("housekeeper", UserRole.STAFF, StaffDuty.HOUSEKEEPING);
        RoomType roomType = roomType();
        Room room = room(roomType, "HK-111", RoomStatus.DIRTY);
        authenticate(frontDesk);
        CleaningTaskResponse task = cleaningTaskService.create(requestFor(room));
        AssignCleaningTaskRequest assign = new AssignCleaningTaskRequest();
        assign.setStaffUserId(housekeeper.getId());
        cleaningTaskService.assign(task.getId(), assign);

        var rooms = cleaningTaskService.getRoomsToClean(org.springframework.data.domain.PageRequest.of(0, 50));
        RoomToCleanResponse entry = rooms.getItems().stream()
                .filter(r -> r.getRoomId().equals(room.getId()))
                .findFirst().orElseThrow();

        assertThat(entry.getOpenTaskId()).isEqualTo(task.getId());
        assertThat(entry.getOpenTaskStatus()).isEqualTo(CleaningTaskStatus.ASSIGNED);
        assertThat(entry.getAssignedToUserId()).isEqualTo(housekeeper.getId());
        assertThat(entry.getAssignedToName()).isEqualTo(housekeeper.getFullName());
    }

    @Test
    void taskHistoryFilterReturnsCompletedTasks() {
        User frontDesk = user("frontdesk", UserRole.STAFF, StaffDuty.FRONT_DESK);
        User housekeeper = user("housekeeper", UserRole.STAFF, StaffDuty.HOUSEKEEPING);
        RoomType roomType = roomType();
        Room room = room(roomType, "HK-112", RoomStatus.DIRTY);
        authenticate(frontDesk);
        CleaningTaskResponse task = cleaningTaskService.create(requestFor(room));
        AssignCleaningTaskRequest assign = new AssignCleaningTaskRequest();
        assign.setStaffUserId(housekeeper.getId());
        task = cleaningTaskService.assign(task.getId(), assign);
        final Long historyTaskId = task.getId();
        authenticate(housekeeper);
        cleaningTaskService.start(historyTaskId);
        cleaningTaskService.complete(historyTaskId);

        var history = cleaningTaskService.getTasks(
                CleaningTaskStatus.COMPLETED, null, null,
                org.springframework.data.domain.PageRequest.of(0, 50));

        assertThat(history.getItems()).extracting(CleaningTaskResponse::getId).contains(historyTaskId);
        assertThat(history.getItems()).allSatisfy(t ->
                assertThat(t.getStatus()).isEqualTo(CleaningTaskStatus.COMPLETED));
    }

    @Test
    void housekeepingCannotCreateOrAssignTasks() {
        User housekeeper = user("housekeeper", UserRole.STAFF, StaffDuty.HOUSEKEEPING);
        RoomType roomType = roomType();
        Room room = room(roomType, "HK-113", RoomStatus.DIRTY);
        authenticate(housekeeper);

        assertThatThrownBy(() -> cleaningTaskService.create(requestFor(room)))
                .isInstanceOf(ForbiddenException.class);

        AssignCleaningTaskRequest assign = new AssignCleaningTaskRequest();
        assign.setStaffUserId(housekeeper.getId());
        assertThatThrownBy(() -> cleaningTaskService.assign(1L, assign))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void frontDeskCannotStartOrCompleteTasks() {
        User frontDesk = user("frontdesk", UserRole.STAFF, StaffDuty.FRONT_DESK);
        authenticate(frontDesk);

        assertThatThrownBy(() -> cleaningTaskService.start(1L))
                .isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> cleaningTaskService.complete(1L))
                .isInstanceOf(ForbiddenException.class);
    }

    @Test
    void cancelOpenTask() {
        User frontDesk = user("frontdesk", UserRole.STAFF, StaffDuty.FRONT_DESK);
        RoomType roomType = roomType();
        Room room = room(roomType, "HK-114", RoomStatus.DIRTY);
        authenticate(frontDesk);
        CleaningTaskResponse task = cleaningTaskService.create(requestFor(room));

        CleaningTaskResponse canceled = cleaningTaskService.cancel(task.getId());
        assertThat(canceled.getStatus()).isEqualTo(CleaningTaskStatus.CANCELED);

        assertThatThrownBy(() -> cleaningTaskService.cancel(task.getId()))
                .isInstanceOf(ConflictException.class);

        // room can get a fresh task after cancellation
        CleaningTaskResponse replacement = cleaningTaskService.create(requestFor(room));
        assertThat(replacement.getStatus()).isEqualTo(CleaningTaskStatus.PENDING);
    }

    @Test
    void createWithAssigneeSetsAssignedDirectly() {
        User frontDesk = user("frontdesk", UserRole.STAFF, StaffDuty.FRONT_DESK);
        User housekeeper = user("housekeeper", UserRole.STAFF, StaffDuty.HOUSEKEEPING);
        RoomType roomType = roomType();
        Room room = room(roomType, "HK-115", RoomStatus.DIRTY);
        authenticate(frontDesk);

        CreateCleaningTaskRequest request = requestFor(room);
        request.setAssignedToUserId(housekeeper.getId());
        CleaningTaskResponse task = cleaningTaskService.create(request);

        assertThat(task.getStatus()).isEqualTo(CleaningTaskStatus.ASSIGNED);
        assertThat(task.getAssignedToUserId()).isEqualTo(housekeeper.getId());
        assertThat(task.getAssignedAt()).isNotNull();
    }

    private CreateCleaningTaskRequest requestFor(Room room) {
        CreateCleaningTaskRequest request = new CreateCleaningTaskRequest();
        request.setRoomId(room.getId());
        request.setTaskDescription("Post check-out cleaning");
        return request;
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
        roomType.setName("Housekeeping Type " + UUID.randomUUID());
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
        reservation.setBookingReference("RS-HK-" + UUID.randomUUID());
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
