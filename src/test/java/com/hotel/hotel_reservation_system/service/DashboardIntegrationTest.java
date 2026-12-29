package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.response.dashboard.DashboardSummaryResponse;
import com.hotel.hotel_reservation_system.enums.CleaningTaskStatus;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.RoomStatus;
import com.hotel.hotel_reservation_system.enums.RoomTypeCategory;
import com.hotel.hotel_reservation_system.enums.ServiceRequestStatus;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.model.CleaningTask;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.Room;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.model.ServiceRequest;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.CleaningTaskRepository;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.RoomRepository;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
import com.hotel.hotel_reservation_system.repository.ServiceRequestRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.security.JwtService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {
    "spring.flyway.enabled=true",
    "spring.jpa.hibernate.ddl-auto=validate",
    "spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect",
    "spring.datasource.driver-class-name=org.postgresql.Driver"
})
@AutoConfigureMockMvc
class DashboardIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17")
        .withDatabaseName("hotel_dashboard_test")
        .withUsername("test")
        .withPassword("test");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private DashboardService dashboardService;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoomTypeRepository roomTypeRepository;
    @Autowired
    private RoomRepository roomRepository;
    @Autowired
    private ReservationRepository reservationRepository;
    @Autowired
    private ServiceRequestRepository serviceRequestRepository;
    @Autowired
    private CleaningTaskRepository cleaningTaskRepository;
    @Autowired
    private org.springframework.test.web.servlet.MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void clearSecurityContext() {
        jdbcTemplate.execute("""
                truncate table notifications, reservation_status_history, room_status_history,
                                   stays, payments, reservations, cleaning_tasks, refresh_tokens,
                                   password_reset_tokens, email_outbox, service_requests,
                                   rooms, room_types, users
                restart identity cascade
                """);
    }

    @Test
    void roomSummaryCountsActiveRoomsByStatus() {
        RoomType roomType = roomType();
        room(roomType, "DS-1", RoomStatus.READY, true);
        room(roomType, "DS-2", RoomStatus.DIRTY, true);
        room(roomType, "DS-3", RoomStatus.MAINTENANCE, true);
        room(roomType, "DS-4", RoomStatus.READY, false);

        var summary = dashboardService.getRoomSummary();

        assertThat(summary.getTotal()).isEqualTo(4);
        assertThat(summary.getActive()).isEqualTo(3);
        assertThat(summary.getInactive()).isEqualTo(1);
        assertThat(summary.getByStatus().get(RoomStatus.READY)).isEqualTo(1);
        assertThat(summary.getByStatus().get(RoomStatus.DIRTY)).isEqualTo(1);
        assertThat(summary.getByStatus().get(RoomStatus.MAINTENANCE)).isEqualTo(1);
        assertThat(summary.getByStatus().get(RoomStatus.OCCUPIED)).isZero();
    }

    @Test
    void staffSummaryCountsRolesAndDuties() {
        user("dash-admin", UserRole.ADMIN, null);
        user("dash-desk", UserRole.STAFF, StaffDuty.FRONT_DESK);
        User inactiveKeeper = user("dash-keeper", UserRole.STAFF, StaffDuty.HOUSEKEEPING);
        inactiveKeeper.setActive(false);
        userRepository.save(inactiveKeeper);
        user("dash-customer", UserRole.CUSTOMER, null);

        var summary = dashboardService.getStaffSummary();

        assertThat(summary.getTotal()).isEqualTo(3);
        assertThat(summary.getActive()).isEqualTo(2);
        assertThat(summary.getInactive()).isEqualTo(1);
        assertThat(summary.getByRole().get(UserRole.ADMIN)).isEqualTo(1);
        assertThat(summary.getByRole().get(UserRole.STAFF)).isEqualTo(1);
        assertThat(summary.getByDuty().get(StaffDuty.FRONT_DESK)).isEqualTo(1);
        assertThat(summary.getByDuty().get(StaffDuty.HOUSEKEEPING)).isZero();
    }

    @Test
    void reservationSummaryTracksArrivalsDeparturesAndStays() {
        User customer = user("dash-customer", UserRole.CUSTOMER, null);
        RoomType roomType = roomType();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        reservation(customer, roomType, today, today.plusDays(1), ReservationStatus.CONFIRMED);
        reservation(customer, roomType, today.minusDays(1), today, ReservationStatus.CHECKED_IN);

        var summary = dashboardService.getReservationSummary();

        assertThat(summary.getTodayArrivals()).isEqualTo(1);
        assertThat(summary.getTodayDepartures()).isEqualTo(1);
        assertThat(summary.getActiveStays()).isZero();
        assertThat(summary.getByStatus().get(ReservationStatus.CONFIRMED)).isEqualTo(1);
        assertThat(summary.getByStatus().get(ReservationStatus.CHECKED_IN)).isEqualTo(1);
        assertThat(summary.getByStatus().get(ReservationStatus.CANCELED)).isZero();
    }

    @Test
    void summaryAggregatesOpenRequestsAndCleaningTasks() {
        User customer = user("dash-customer", UserRole.CUSTOMER, null);
        RoomType roomType = roomType();
        Room room = room(roomType, "DS-9", RoomStatus.DIRTY, true);
        serviceRequest(customer, ServiceRequestStatus.REQUESTED);
        serviceRequest(customer, ServiceRequestStatus.COMPLETED);
        cleaningTask(room, CleaningTaskStatus.PENDING);
        cleaningTask(room, CleaningTaskStatus.COMPLETED);
        user("dash-customer2", UserRole.CUSTOMER, null);

        var summary = dashboardService.getSummary();

        assertThat(summary.getDate()).isEqualTo(LocalDate.now(ZoneOffset.UTC));
        assertThat(summary.getOpenServiceRequests()).isEqualTo(1);
        assertThat(summary.getOpenCleaningTasks()).isEqualTo(1);
        assertThat(summary.getGuestAccounts()).isEqualTo(2);
        assertThat(summary.getRooms().getActive()).isEqualTo(1);
        assertThat(summary.getStaff().getActive()).isZero();
        assertThat(summary.getReservations().getByStatus()).isNotEmpty();
    }

    @Test
    void dashboardEndpointsRequireAdminRole() throws Exception {
        User admin = user("dash-admin", UserRole.ADMIN, null);
        User staff = user("dash-staff", UserRole.STAFF, StaffDuty.FRONT_DESK);

        mockMvc.perform(get("/api/v1/dashboard/summary")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(admin))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.rooms").exists())
                .andExpect(jsonPath("$.data.staff").exists())
                .andExpect(jsonPath("$.data.reservations").exists());

        mockMvc.perform(get("/api/v1/dashboard/summary")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(staff))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/dashboard/rooms"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/dashboard/staff")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(admin))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.byRole").exists());

        mockMvc.perform(get("/api/v1/dashboard/reservations")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(admin))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.todayArrivals").exists());
    }

    private void serviceRequest(User customer, ServiceRequestStatus status) {
        ServiceRequest request = new ServiceRequest();
        request.setCustomer(customer);
        request.setCategory("towels");
        request.setTitle("Extra towels " + UUID.randomUUID());
        request.setStatus(status);
        serviceRequestRepository.save(request);
    }

    private void cleaningTask(Room room, CleaningTaskStatus status) {
        CleaningTask task = new CleaningTask();
        task.setRoom(room);
        task.setStatus(status);
        cleaningTaskRepository.save(task);
    }

    private RoomType roomType() {
        RoomType roomType = new RoomType();
        roomType.setName("Dashboard Type " + UUID.randomUUID());
        roomType.setCategory(RoomTypeCategory.STANDARD);
        roomType.setBasePrice(new BigDecimal("100.00"));
        roomType.setMaxOccupancy(2);
        roomType.setActive(true);
        return roomTypeRepository.save(roomType);
    }

    private Room room(RoomType roomType, String number, RoomStatus status, boolean active) {
        Room room = new Room();
        room.setRoomType(roomType);
        room.setRoomNumber(number + "-" + UUID.randomUUID().toString().substring(0, 6));
        room.setStatus(status);
        room.setActive(active);
        return roomRepository.save(room);
    }

    private Reservation reservation(User customer, RoomType roomType, LocalDate checkIn,
                                    LocalDate checkOut, ReservationStatus status) {
        Reservation reservation = new Reservation();
        reservation.setBookingReference("RS-DSH-" + UUID.randomUUID());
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
        reservation.setStatus(status);
        reservation.setSource(com.hotel.hotel_reservation_system.enums.ReservationSource.WEBSITE);
        reservation.setCreatedBy(customer);
        return reservationRepository.saveAndFlush(reservation);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private String token(User user) {
        CustomUserDetails principal = new CustomUserDetails(user);
        return jwtService.generateAccessToken(principal, Map.of("role", principal.getRole().name()));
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
}
