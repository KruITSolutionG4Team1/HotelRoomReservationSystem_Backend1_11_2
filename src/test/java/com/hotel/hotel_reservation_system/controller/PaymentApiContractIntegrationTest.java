package com.hotel.hotel_reservation_system.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hotel.hotel_reservation_system.enums.ReservationSource;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.RoomTypeCategory;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.model.Hotel;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.HotelRepository;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.security.JwtService;
import com.hotel.hotel_reservation_system.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:payment_api_contract;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "app.payment.simulation-mode=APPROVE",
        "app.payment.simulation-delay-ms=0"
})
@AutoConfigureMockMvc
class PaymentApiContractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private JwtService jwtService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoomTypeRepository roomTypeRepository;
    @Autowired
    private ReservationRepository reservationRepository;
    @Autowired
    private HotelRepository hotelRepository;

    @MockitoBean
    private NotificationService notificationService;

    @Test
    void frontendFlowCoversAuthIdempotencySettlementReceiptsAndRefunds() throws Exception {
        User customer = user("contract-customer", UserRole.CUSTOMER, null);
        User otherCustomer = user("contract-other", UserRole.CUSTOMER, null);
        User staff = user("contract-staff", UserRole.STAFF, StaffDuty.FRONT_DESK);
        User admin = user("contract-admin", UserRole.ADMIN, null);
        hotel();
        Reservation reservation = reservation(customer, roomType(), new BigDecimal("200.00"));
        String bookingReference = reservation.getBookingReference();
        String recordKey = UUID.randomUUID().toString();

        mockMvc.perform(post("/api/v1/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recordBody(bookingReference, recordKey, "CASH", null)))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/payments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recordBody(bookingReference, recordKey, "CASH", null)))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/payments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(staff))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recordBody(bookingReference, null, "CASH", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errors.idempotencyKey").exists());

        MvcResult recordResult = mockMvc.perform(post("/api/v1/payments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(staff))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recordBody(bookingReference, recordKey, "CASH", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Payment recorded"))
                .andExpect(jsonPath("$.data.bookingReference").value(bookingReference))
                .andExpect(jsonPath("$.data.paymentMethod").value("CASH"))
                .andExpect(jsonPath("$.data.paymentStatus").value("SUCCESSFUL"))
                .andExpect(jsonPath("$.data.idempotencyKey").value(recordKey))
                .andExpect(jsonPath("$.data.receiptNumber").isNotEmpty())
                .andReturn();

        JsonNode payment = json(recordResult).path("data");
        long paymentId = payment.path("id").asLong();
        String receiptNumber = payment.path("receiptNumber").asText();

        mockMvc.perform(post("/api/v1/payments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(staff))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recordBody(bookingReference, recordKey, "CASH", null)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(paymentId))
                .andExpect(jsonPath("$.data.receiptNumber").value(receiptNumber));

        mockMvc.perform(get("/api/v1/payments/" + paymentId + "/receipt")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.receiptNumber").value(receiptNumber))
                .andExpect(jsonPath("$.data.hotelName").value("Contract Test Hotel"));

        mockMvc.perform(get("/api/v1/receipts/" + receiptNumber)
                        .header(HttpHeaders.AUTHORIZATION, bearer(customer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.receiptNumber").value(receiptNumber));

        MvcResult paymentPdf = mockMvc.perform(get("/api/v1/payments/" + paymentId + "/receipt/pdf")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customer)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString("attachment;")))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "no-store"))
                .andReturn();
        assertThat(paymentPdf.getResponse().getContentAsByteArray())
                .startsWith("%PDF-".getBytes(StandardCharsets.ISO_8859_1));

        MvcResult receiptPdf = mockMvc.perform(get("/api/v1/receipts/" + receiptNumber + "/pdf")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customer)))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PDF))
                .andExpect(header().string(HttpHeaders.CONTENT_DISPOSITION, containsString(".pdf")))
                .andReturn();
        assertThat(receiptPdf.getResponse().getContentAsByteArray())
                .startsWith("%PDF-".getBytes(StandardCharsets.ISO_8859_1));

        mockMvc.perform(get("/api/v1/payments/" + paymentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherCustomer)))
                .andExpect(status().isForbidden());

        String intentKey = UUID.randomUUID().toString();
        MvcResult intentResult = mockMvc.perform(post("/api/v1/payments/simulated/initiate")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(intentBody(bookingReference, intentKey)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.paymentStatus").value("PENDING"))
                .andExpect(jsonPath("$.data.paymentMethod").value("SIMULATED_ONLINE"))
                .andExpect(jsonPath("$.data.simulated").value(true))
                .andExpect(jsonPath("$.data.simulationReference").isNotEmpty())
                .andReturn();

        JsonNode intent = json(intentResult).path("data");
        long intentId = intent.path("paymentId").asLong();
        String simulationReference = intent.path("simulationReference").asText();

        mockMvc.perform(post("/api/v1/payments/simulated/initiate")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(intentBody(bookingReference, intentKey)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.paymentId").value(intentId))
                .andExpect(jsonPath("$.data.simulationReference").value(simulationReference));

        mockMvc.perform(post("/api/v1/payments/simulated/" + intentId + "/settle")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(settleBody(simulationReference)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("SUCCESSFUL"))
                .andExpect(jsonPath("$.data.simulated").value(true));

        mockMvc.perform(get("/api/v1/payments/reservations/" + bookingReference + "/balance")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullyPaid").value(true));

        String refundKey = UUID.randomUUID().toString();
        MvcResult refundResult = mockMvc.perform(post("/api/v1/refunds")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refundBody(bookingReference, paymentId, "40.00", refundKey)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.refundStatus").value("PENDING"))
                .andExpect(jsonPath("$.data.paymentId").value(paymentId))
                .andReturn();

        long refundId = json(refundResult).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/refunds")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refundBody(bookingReference, paymentId, "40.00", refundKey)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(refundId));

        mockMvc.perform(post("/api/v1/refunds")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(refundBody(bookingReference, paymentId, "200.00", UUID.randomUUID().toString())))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/refunds/" + refundId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customer))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/refunds/" + refundId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.refundStatus").value("APPROVED"));

        String refundReference = "RFND-E2E-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(Locale.ROOT);
        mockMvc.perform(post("/api/v1/refunds/" + refundId + "/process")
                        .header(HttpHeaders.AUTHORIZATION, bearer(admin))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refundReference\":\"" + refundReference + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.refundStatus").value("PROCESSED"))
                .andExpect(jsonPath("$.data.refundReference").value(refundReference));

        mockMvc.perform(get("/api/v1/payments/" + paymentId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(customer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("PARTIALLY_REFUNDED"))
                .andExpect(jsonPath("$.data.refundedAmount").value(40.00));

        mockMvc.perform(get("/api/v1/payments/reservations/" + bookingReference + "/balance")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customer)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.netPaidAmount").value(160.00))
                .andExpect(jsonPath("$.data.outstandingBalance").value(40.00));
    }

    @Test
    void paymentRecordingRejectsFutureKhqrAndBankTransferWithoutReference() throws Exception {
        User customer = user("contract-validation-customer", UserRole.CUSTOMER, null);
        User staff = user("contract-validation-staff", UserRole.STAFF, StaffDuty.FRONT_DESK);
        Reservation reservation = reservation(customer, roomType(), new BigDecimal("200.00"));
        String bookingReference = reservation.getBookingReference();

        mockMvc.perform(post("/api/v1/payments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(staff))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recordBody(bookingReference, UUID.randomUUID().toString(), "KHQR", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("KHQR")));

        mockMvc.perform(post("/api/v1/payments")
                        .header(HttpHeaders.AUTHORIZATION, bearer(staff))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(recordBody(bookingReference, UUID.randomUUID().toString(), "BANK_TRANSFER", null)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Bank transfer requires a transaction reference")));
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8));
    }

    private String bearer(User user) {
        return "Bearer " + jwtService.generateAccessToken(new CustomUserDetails(user), Map.of());
    }

    private User user(String prefix, UserRole role, StaffDuty duty) {
        User user = new User();
        user.setFullName("Contract " + prefix);
        user.setEmail(prefix + "-" + UUID.randomUUID() + "@example.com");
        user.setPhone("+85512345678");
        user.setPasswordHash("hash");
        user.setRole(role);
        user.setStaffDuty(duty);
        user.setEmailVerified(true);
        user.setActive(true);
        return userRepository.save(user);
    }

    private Hotel hotel() {
        return hotelRepository.findFirstBySingletonKeyOrderByIdAsc(1).orElseGet(() -> {
            Hotel hotel = new Hotel();
            hotel.setSingletonKey(1);
            hotel.setHotelName("Contract Test Hotel");
            hotel.setAddress("1 Main Street");
            hotel.setCity("Phnom Penh");
            hotel.setCountry("Cambodia");
            hotel.setPhone("+85512345678");
            hotel.setEmail("receipts@example.com");
            return hotelRepository.save(hotel);
        });
    }

    private RoomType roomType() {
        RoomType roomType = new RoomType();
        roomType.setName("Contract Type " + UUID.randomUUID());
        roomType.setCategory(RoomTypeCategory.STANDARD);
        roomType.setBasePrice(new BigDecimal("100.00"));
        roomType.setMaxOccupancy(2);
        roomType.setActive(true);
        return roomTypeRepository.save(roomType);
    }

    private Reservation reservation(User customer, RoomType roomType, BigDecimal totalAmount) {
        LocalDate checkIn = LocalDate.now(ZoneOffset.UTC).plusDays(10);
        Reservation reservation = new Reservation();
        reservation.setBookingReference("RS-CTR-" + UUID.randomUUID());
        reservation.setCustomer(customer);
        reservation.setRoomType(roomType);
        reservation.setCheckInDate(checkIn);
        reservation.setCheckOutDate(checkIn.plusDays(2));
        reservation.setAdults(1);
        reservation.setChildren(0);
        reservation.setGuestCount(1);
        reservation.setRoomQuantity(1);
        reservation.setNightlyRate(new BigDecimal("100.00"));
        reservation.setNumberOfNights(2);
        reservation.setSubtotal(totalAmount);
        reservation.setTaxRate(BigDecimal.ZERO);
        reservation.setTaxAmount(BigDecimal.ZERO);
        reservation.setAdditionalFees(BigDecimal.ZERO);
        reservation.setDiscountAmount(BigDecimal.ZERO);
        reservation.setTotalAmount(totalAmount);
        reservation.setCurrency("USD");
        reservation.setStatus(ReservationStatus.CONFIRMED);
        reservation.setSource(ReservationSource.WEBSITE);
        reservation.setPendingExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(15));
        reservation.setCreatedBy(customer);
        return reservationRepository.saveAndFlush(reservation);
    }

    private String recordBody(
            String bookingReference,
            String idempotencyKey,
            String paymentMethod,
            String transactionReference
    ) {
        StringBuilder body = new StringBuilder("""
                {
                  "bookingReference": "%s",
                  "amount": 100.00,
                  "paymentMethod": "%s",
                  "paymentType": "BALANCE"
                """.formatted(bookingReference, paymentMethod));
        if (transactionReference != null) {
            body.append(",\n  \"transactionReference\": \"").append(transactionReference).append("\"");
        }
        if (idempotencyKey != null) {
            body.append(",\n  \"idempotencyKey\": \"").append(idempotencyKey).append("\"");
        }
        return body.append("\n}").toString();
    }

    private String intentBody(String bookingReference, String idempotencyKey) {
        return """
                {
                  "bookingReference": "%s",
                  "amount": 100.00,
                  "paymentType": "BALANCE",
                  "idempotencyKey": "%s"
                }
                """.formatted(bookingReference, idempotencyKey);
    }

    private String settleBody(String simulationReference) {
        return """
                {
                  "simulationReference": "%s"
                }
                """.formatted(simulationReference);
    }

    private String refundBody(
            String bookingReference,
            long paymentId,
            String amount,
            String requestKey
    ) {
        return """
                {
                  "bookingReference": "%s",
                  "paymentId": %d,
                  "amount": %s,
                  "reason": "Customer canceled stay",
                  "requestKey": "%s"
                }
                """.formatted(bookingReference, paymentId, amount, requestKey);
    }
}
