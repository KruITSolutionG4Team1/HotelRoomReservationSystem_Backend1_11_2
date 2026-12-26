package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.enums.PaymentMethod;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.enums.PaymentType;
import com.hotel.hotel_reservation_system.enums.RefundStatus;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.RoomStatus;
import com.hotel.hotel_reservation_system.enums.RoomTypeCategory;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.model.Refund;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.Room;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.PaymentRepository;
import com.hotel.hotel_reservation_system.repository.RefundRepository;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.RoomRepository;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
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
import java.time.LocalDateTime;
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
class ReportIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17")
        .withDatabaseName("hotel_reports_test")
        .withUsername("test")
        .withPassword("test");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private ReportService reportService;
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
    private PaymentRepository paymentRepository;
    @Autowired
    private RefundRepository refundRepository;
    @Autowired
    private org.springframework.test.web.servlet.MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanup() {
        jdbcTemplate.execute("""
                truncate table notifications, reservation_status_history, room_status_history,
                                   stays, refunds, payments, reservations, cleaning_tasks, refresh_tokens,
                                   password_reset_tokens, email_outbox, service_requests,
                                   rooms, room_types, users, audit_logs
                restart identity cascade
                """);
    }

    @Test
    void revenueReportUsesCollectedPaymentsMinusProcessedRefunds() {
        User customer = user("rep-customer", UserRole.CUSTOMER, null);
        RoomType roomType = roomType();
        Reservation reservation = reservation(customer, roomType);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        Payment collected = payment(reservation, new BigDecimal("100.00"), PaymentMethod.CASH, PaymentStatus.SUCCESSFUL, now);
        payment(reservation, new BigDecimal("50.00"), PaymentMethod.CASH, PaymentStatus.PENDING, null);
        payment(reservation, new BigDecimal("40.00"), PaymentMethod.BANK_TRANSFER, PaymentStatus.REFUNDED, now);
        refund(reservation, collected, new BigDecimal("30.00"), RefundStatus.PROCESSED, now);

        var report = reportService.getRevenue(now.minusHours(1), now.plusHours(1));

        assertThat(report.getGrossCollected()).isEqualByComparingTo("140.00");
        assertThat(report.getProcessedRefunds()).isEqualByComparingTo("30.00");
        assertThat(report.getNetRevenue()).isEqualByComparingTo("110.00");
        assertThat(report.getPaymentCount()).isEqualTo(2);
        assertThat(report.getRefundCount()).isEqualTo(1);
        assertThat(report.getByMethod().get(PaymentMethod.CASH).getCount()).isEqualTo(1);
        assertThat(report.getByMethod().get(PaymentMethod.CASH).getAmount()).isEqualByComparingTo("100.00");
        assertThat(report.getByMethod().get(PaymentMethod.BANK_TRANSFER).getAmount()).isEqualByComparingTo("40.00");

        var empty = reportService.getRevenue(now.minusDays(30), now.minusDays(29));
        assertThat(empty.getGrossCollected()).isEqualByComparingTo("0.00");
        assertThat(empty.getNetRevenue()).isEqualByComparingTo("0.00");
        assertThat(empty.getPaymentCount()).isZero();
    }

    @Test
    void paymentAndRefundSummariesGroupByStatusAndMethod() {
        User customer = user("rep-customer", UserRole.CUSTOMER, null);
        RoomType roomType = roomType();
        Reservation reservation = reservation(customer, roomType);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);

        Payment paid = payment(reservation, new BigDecimal("100.00"), PaymentMethod.CASH, PaymentStatus.SUCCESSFUL, now);
        payment(reservation, new BigDecimal("25.00"), PaymentMethod.KHQR, PaymentStatus.FAILED, null);
        refund(reservation, paid, new BigDecimal("10.00"), RefundStatus.PENDING, null);
        refund(reservation, paid, new BigDecimal("20.00"), RefundStatus.PROCESSED, now);

        var payments = reportService.getPayments(null, null);
        assertThat(payments.getTotal()).isEqualTo(2);
        assertThat(payments.getTotalAmount()).isEqualByComparingTo("125.00");
        assertThat(payments.getByStatus().get(PaymentStatus.SUCCESSFUL).getCount()).isEqualTo(1);
        assertThat(payments.getByStatus().get(PaymentStatus.FAILED).getAmount()).isEqualByComparingTo("25.00");
        assertThat(payments.getByStatus().get(PaymentStatus.PENDING).getCount()).isZero();
        assertThat(payments.getByMethod().get(PaymentMethod.KHQR).getCount()).isEqualTo(1);
        assertThat(payments.getByMethod().get(PaymentMethod.SIMULATED_ONLINE).getCount()).isZero();

        var refunds = reportService.getRefunds(null, null);
        assertThat(refunds.getTotal()).isEqualTo(2);
        assertThat(refunds.getTotalAmount()).isEqualByComparingTo("30.00");
        assertThat(refunds.getByStatus().get(RefundStatus.PENDING).getCount()).isEqualTo(1);
        assertThat(refunds.getByStatus().get(RefundStatus.PROCESSED).getAmount()).isEqualByComparingTo("20.00");
    }

    @Test
    void reservationReportCountsByStatus() {
        User customer = user("rep-customer", UserRole.CUSTOMER, null);
        RoomType roomType = roomType();
        reservation(customer, roomType);
        reservation(customer, roomType);
        Reservation canceled = reservation(customer, roomType);
        canceled.setStatus(ReservationStatus.CANCELED);
        reservationRepository.save(canceled);

        var report = reportService.getReservations(null, null);

        assertThat(report.getTotal()).isEqualTo(3);
        assertThat(report.getByStatus().get(ReservationStatus.CONFIRMED)).isEqualTo(2);
        assertThat(report.getByStatus().get(ReservationStatus.CANCELED)).isEqualTo(1);
        assertThat(report.getByStatus().get(ReservationStatus.CHECKED_IN)).isZero();
    }

    @Test
    void inventoryAndOccupancyReportsReflectRoomStates() {
        RoomType standard = roomType();
        RoomType suite = roomType();
        room(standard, "RP-1", RoomStatus.READY, true);
        room(standard, "RP-2", RoomStatus.READY, true);
        room(standard, "RP-3", RoomStatus.OCCUPIED, true);
        room(standard, "RP-4", RoomStatus.MAINTENANCE, true);
        room(standard, "RP-5", RoomStatus.DIRTY, false);
        room(suite, "RP-6", RoomStatus.OCCUPIED, true);

        var inventory = reportService.getInventory();
        assertThat(inventory.getTotal()).isEqualTo(6);
        assertThat(inventory.getActive()).isEqualTo(5);
        assertThat(inventory.getInactive()).isEqualTo(1);
        assertThat(inventory.getByStatus().get(RoomStatus.READY)).isEqualTo(2);
        assertThat(inventory.getByStatus().get(RoomStatus.OCCUPIED)).isEqualTo(2);
        assertThat(inventory.getByStatus().get(RoomStatus.DIRTY)).isZero();
        assertThat(inventory.getByRoomType()).hasSize(2);
        assertThat(inventory.getByRoomType().stream()
                .filter(row -> row.getRoomTypeName().equals(standard.getName()))
                .findFirst().orElseThrow().getOccupied()).isEqualTo(1);
        assertThat(inventory.getByRoomType().stream()
                .filter(row -> row.getRoomTypeName().equals(suite.getName()))
                .findFirst().orElseThrow().getOccupied()).isEqualTo(1);

        var occupancy = reportService.getOccupancy();
        assertThat(occupancy.getTotalRooms()).isEqualTo(6);
        assertThat(occupancy.getActiveRooms()).isEqualTo(5);
        assertThat(occupancy.getOccupiedRooms()).isEqualTo(2);
        assertThat(occupancy.getOccupancyRate()).isEqualByComparingTo("40.0");
        assertThat(occupancy.getByRoomType().stream()
                .filter(row -> row.getRoomTypeName().equals(standard.getName()))
                .findFirst().orElseThrow().getOccupancyRate()).isEqualByComparingTo("25.0");
        assertThat(occupancy.getByRoomType().stream()
                .filter(row -> row.getRoomTypeName().equals(suite.getName()))
                .findFirst().orElseThrow().getOccupancyRate()).isEqualByComparingTo("100.0");
    }

    @Test
    void reportEndpointsRequireAdminRole() throws Exception {
        User admin = user("rep-admin", UserRole.ADMIN, null);
        User staff = user("rep-staff", UserRole.STAFF, StaffDuty.FRONT_DESK);

        mockMvc.perform(get("/api/v1/reports/revenue")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(admin))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.netRevenue").exists())
                .andExpect(jsonPath("$.data.grossCollected").exists());

        mockMvc.perform(get("/api/v1/reports/inventory")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(admin))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.byRoomType").exists());

        mockMvc.perform(get("/api/v1/reports/occupancy")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(admin))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.occupancyRate").exists());

        mockMvc.perform(get("/api/v1/reports/staff")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(admin))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.byRole").exists());

        mockMvc.perform(get("/api/v1/reports/revenue")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(staff))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/reports/revenue"))
                .andExpect(status().isUnauthorized());
    }

    private Payment payment(Reservation reservation, BigDecimal amount, PaymentMethod method,
                            PaymentStatus status, LocalDateTime paidAt) {
        Payment payment = new Payment();
        payment.setReservation(reservation);
        payment.setPaymentType(PaymentType.BALANCE);
        payment.setPaymentMethod(method);
        payment.setPaymentStatus(status);
        payment.setAmount(amount);
        payment.setCurrency("USD");
        payment.setPaidAt(paidAt);
        return paymentRepository.saveAndFlush(payment);
    }

    private void refund(Reservation reservation, Payment payment, BigDecimal amount,
                        RefundStatus status, LocalDateTime completedAt) {
        Refund refund = new Refund();
        refund.setReservation(reservation);
        refund.setPayment(payment);
        refund.setAmount(amount);
        refund.setCurrency("USD");
        refund.setReason("report test reason");
        refund.setRefundStatus(status);
        refund.setRequestedBy(reservation.getCustomer());
        refund.setRefundReference("RFD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        refund.setCompletedAt(completedAt);
        refundRepository.saveAndFlush(refund);
    }

    private RoomType roomType() {
        RoomType roomType = new RoomType();
        roomType.setName("Report Type " + UUID.randomUUID());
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

    private Reservation reservation(User customer, RoomType roomType) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Reservation reservation = new Reservation();
        reservation.setBookingReference("RS-RPT-" + UUID.randomUUID());
        reservation.setCustomer(customer);
        reservation.setRoomType(roomType);
        reservation.setCheckInDate(today);
        reservation.setCheckOutDate(today.plusDays(1));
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
