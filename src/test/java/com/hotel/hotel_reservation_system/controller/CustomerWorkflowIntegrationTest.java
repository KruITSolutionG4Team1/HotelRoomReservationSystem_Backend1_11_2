package com.hotel.hotel_reservation_system.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.ReviewStatus;
import com.hotel.hotel_reservation_system.enums.RoomStatus;
import com.hotel.hotel_reservation_system.enums.RoomTypeCategory;
import com.hotel.hotel_reservation_system.enums.ServiceRequestStatus;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.model.Hotel;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.ReservationStatusHistory;
import com.hotel.hotel_reservation_system.model.Room;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.HotelRepository;
import com.hotel.hotel_reservation_system.repository.PaymentRepository;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.ReservationStatusHistoryRepository;
import com.hotel.hotel_reservation_system.repository.ReviewRepository;
import com.hotel.hotel_reservation_system.repository.RoomRepository;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
import com.hotel.hotel_reservation_system.repository.ServiceRequestRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.security.JwtService;
import com.hotel.hotel_reservation_system.service.EmailService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:customer_workflow;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "app.payment.simulation-mode=APPROVE",
        "app.payment.simulation-delay-ms=0"
})
@AutoConfigureMockMvc
class CustomerWorkflowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private JwtService jwtService;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private RoomTypeRepository roomTypeRepository;
    @Autowired
    private RoomRepository roomRepository;
    @Autowired
    private ReservationRepository reservationRepository;
    @Autowired
    private ReservationStatusHistoryRepository reservationStatusHistoryRepository;
    @Autowired
    private ServiceRequestRepository serviceRequestRepository;
    @Autowired
    private ReviewRepository reviewRepository;
    @Autowired
    private PaymentRepository paymentRepository;

    @MockitoBean
    private EmailService emailService;

    @Test
    void customerWorkflowCompletesEndToEnd() throws Exception {
        Session session = registerVerifyAndLoginCustomer();
        String customerToken = session.token();
        User customer = userRepository.findByEmailIgnoreCase(session.email()).orElseThrow();
        User admin = user("workflow-admin", UserRole.ADMIN, null);
        String adminToken = token(admin);
        hotel();
        RoomType roomType = roomTypeWithRooms();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate startDate = today.plusDays(1);
        LocalDate endDate = today.plusDays(3);

        mockMvc.perform(get("/api/v1/me/profile").header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(session.email()));

        mockMvc.perform(put("/api/v1/me/profile")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Workflow Customer Updated\",\"phone\":\"+85598765432\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Workflow Customer Updated"));

        mockMvc.perform(get("/api/v1/room-types/" + roomType.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value(roomType.getName()));

        mockMvc.perform(get("/api/v1/availability/room-types/" + roomType.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken))
                        .param("checkInDate", startDate.toString())
                        .param("checkOutDate", endDate.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.availableRooms").value(org.hamcrest.Matchers.greaterThanOrEqualTo(1)));

        String bookingReference = createReservation(customerToken, roomType.getId(), startDate, endDate);
        Reservation reservation = reservationRepository.findByBookingReference(bookingReference).orElseThrow();
        confirmReservation(adminToken, bookingReference);

        long paymentId = payBySimulation(customerToken, bookingReference, reservation.getTotalAmount());
        assertThat(paymentRepository.findById(paymentId).orElseThrow().getPaymentStatus())
                .isEqualTo(PaymentStatus.SUCCESSFUL);

        mockMvc.perform(get("/api/v1/payments/reservations/" + bookingReference)
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value(paymentId));

        MvcResult receipt = mockMvc.perform(get("/api/v1/payments/" + paymentId + "/receipt")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookingReference").value(bookingReference))
                .andExpect(jsonPath("$.data.receiptNumber").isNotEmpty())
                .andReturn();
        assertThat(json(receipt).path("data").path("receiptNumber").asText()).isNotBlank();

        mockMvc.perform(get("/api/v1/me/reservations")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken))
                        .param("status", "CONFIRMED"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].bookingReference").value(bookingReference));

        mockMvc.perform(get("/api/v1/me/reservations/" + bookingReference)
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookingReference").value(bookingReference))
                .andExpect(jsonPath("$.data.paymentSummary").exists());

        String modificationBody = """
                {
                  "checkInDate": "%s",
                  "checkOutDate": "%s",
                  "adults": 1,
                  "children": 0,
                  "roomQuantity": 1,
                  "reason": "Quiet floor request",
                   "specialRequests": "Please assign a quiet room"
                 }
                 """.formatted(startDate, endDate);
        mockMvc.perform(post("/api/v1/me/reservations/" + bookingReference + "/modification-preview")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(modificationBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.eligible").value(true))
                .andExpect(jsonPath("$.data.applied").value(false));

        mockMvc.perform(patch("/api/v1/me/reservations/" + bookingReference)
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(modificationBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.applied").value(true));

        MvcResult serviceRequestResult = mockMvc.perform(post("/api/v1/service-requests")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "reservationId": %d,
                                  "category": "EXTRA_TOWELS",
                                  "title": "Extra towels",
                                  "description": "Please bring two more towels"
                                }
                                """.formatted(reservation.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("REQUESTED"))
                .andReturn();
        long serviceRequestId = json(serviceRequestResult).path("data").path("id").asLong();

        mockMvc.perform(get("/api/v1/service-requests")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].id").value(serviceRequestId));

        mockMvc.perform(post("/api/v1/staff/service-requests/" + serviceRequestId + "/acknowledge")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACKNOWLEDGED"));

        mockMvc.perform(get("/api/v1/service-requests/" + serviceRequestId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("ACKNOWLEDGED"));

        String stayReference = createReservation(customerToken, roomType.getId(), today, today.plusDays(2));
        Reservation stayReservation = reservationRepository.findByBookingReference(stayReference).orElseThrow();
        confirmReservation(adminToken, stayReference);
        runLifecycle(adminToken, stayReference);

        MvcResult reviewResult = mockMvc.perform(post("/api/v1/reviews")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "reservationId": %d,
                                  "rating": 5,
                                  "comment": "Excellent stay"
                                }
                                """.formatted(stayReservation.getId())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn();
        long reviewId = json(reviewResult).path("data").path("id").asLong();

        mockMvc.perform(get("/api/v1/reviews/mine").header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].id").value(reviewId));

        mockMvc.perform(get("/api/v1/reviews/public"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isEmpty());

        mockMvc.perform(post("/api/v1/staff/reviews/" + reviewId + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PUBLISHED"));

        mockMvc.perform(get("/api/v1/reviews/public"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].id").value(reviewId));

        MvcResult notifications = mockMvc.perform(get("/api/v1/notifications")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isNotEmpty())
                .andReturn();
        long notificationId = json(notifications).path("data").path("items").get(0).path("id").asLong();

        mockMvc.perform(patch("/api/v1/notifications/" + notificationId + "/read")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.read").value(true));

        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.unreadCount").exists());

        String cancellationReference = createReservation(customerToken, roomType.getId(), today.plusDays(7), today.plusDays(9));
        Reservation cancellationReservation = reservationRepository.findByBookingReference(cancellationReference).orElseThrow();
        confirmReservation(adminToken, cancellationReference);
        long cancellationPaymentId = payBySimulation(customerToken, cancellationReference, cancellationReservation.getTotalAmount());

        mockMvc.perform(get("/api/v1/refunds")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken))
                        .param("bookingReference", cancellationReference))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items").isEmpty());

        mockMvc.perform(post("/api/v1/me/reservations/" + cancellationReference + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Travel plans changed\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELED"))
                .andExpect(jsonPath("$.data.refundEligible").value(true));

        MvcResult refundResult = mockMvc.perform(post("/api/v1/refunds")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bookingReference": "%s",
                                  "paymentId": %d,
                                  "amount": %s,
                                  "reason": "Canceled stay",
                                  "requestKey": "%s"
                                }
                                """.formatted(
                                cancellationReference,
                                cancellationPaymentId,
                                cancellationReservation.getTotalAmount().toPlainString(),
                                UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.refundStatus").value("PENDING"))
                .andReturn();
        long refundId = json(refundResult).path("data").path("id").asLong();

        mockMvc.perform(post("/api/v1/refunds/" + refundId + "/approve")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.refundStatus").value("APPROVED"));

        mockMvc.perform(post("/api/v1/refunds/" + refundId + "/process")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refundReference\":\"RFND-WF-" + UUID.randomUUID().toString().substring(0, 8) + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.refundStatus").value("PROCESSED"));

        Reservation persisted = reservationRepository.findByBookingReference(stayReference).orElseThrow();
        assertThat(persisted.getCustomer().getId()).isEqualTo(customer.getId());
        assertThat(persisted.getStatus()).isEqualTo(ReservationStatus.COMPLETED);
        assertThat(serviceRequestRepository.findById(serviceRequestId).orElseThrow().getStatus())
                .isEqualTo(ServiceRequestStatus.ACKNOWLEDGED);
        assertThat(reviewRepository.findById(reviewId).orElseThrow().getStatus()).isEqualTo(ReviewStatus.PUBLISHED);
        assertThat(reservationStatusHistoryRepository.findByReservationIdOrderByCreatedAtAsc(stayReservation.getId()))
                .extracting(ReservationStatusHistory::getNewStatus)
                .contains(
                        ReservationStatus.PENDING,
                        ReservationStatus.CONFIRMED,
                        ReservationStatus.CHECKED_IN,
                        ReservationStatus.CHECKED_OUT,
                        ReservationStatus.COMPLETED
                );
    }

    @Test
    void customerWorkflowRejectsInvalidPayloadsAndCrossCustomerAccess() throws Exception {
        Session session = registerVerifyAndLoginCustomer();
        String customerToken = session.token();
        User otherCustomer = user("negative-other", UserRole.CUSTOMER, null);
        String otherToken = token(otherCustomer);
        User admin = user("negative-admin", UserRole.ADMIN, null);
        String adminToken = token(admin);
        hotel();
        RoomType roomType = roomTypeWithRooms();
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate startDate = today.plusDays(1);
        LocalDate endDate = today.plusDays(3);

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Bad Email\",\"email\":\"not-an-email\",\"phone\":\"+85512345678\",\"password\":\"Password1!\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/v1/reservations")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservationBody(roomType.getId(), today.plusDays(2), today)))
                .andExpect(status().isBadRequest());

        String bookingReference = createReservation(customerToken, roomType.getId(), startDate, endDate);
        Reservation reservation = reservationRepository.findByBookingReference(bookingReference).orElseThrow();
        confirmReservation(adminToken, bookingReference);

        mockMvc.perform(get("/api/v1/me/reservations/" + bookingReference)
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherToken)))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/v1/me/reservations/" + bookingReference)
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "checkInDate": "%s",
                                  "checkOutDate": "%s",
                                  "adults": 1,
                                  "children": 0,
                                  "roomQuantity": 1,
                                  "reason": "Unauthorized"
                                }
                                """.formatted(startDate, endDate)))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/me/reservations/" + bookingReference + "/cancel")
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Unauthorized\"}"))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/me/reservations/" + bookingReference + "/modification-preview")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "checkInDate": "%s",
                                  "checkOutDate": "%s",
                                  "adults": 0,
                                  "children": 0,
                                  "roomQuantity": 1,
                                  "reason": "Invalid guests"
                                }
                                """.formatted(startDate, endDate)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));

        mockMvc.perform(post("/api/v1/service-requests")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "reservationId": %d,
                                  "category": "UNKNOWN",
                                  "title": "Invalid category"
                                }
                                """.formatted(reservation.getId())))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("category")));

        mockMvc.perform(post("/api/v1/payments/simulated/initiate")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bookingReference": "%s",
                                  "amount": 0,
                                  "paymentType": "BALANCE",
                                  "idempotencyKey": "%s"
                                }
                                """.formatted(bookingReference, UUID.randomUUID())))
                .andExpect(status().isBadRequest());

        String stayReference = createReservation(customerToken, roomType.getId(), today, today.plusDays(2));
        Reservation stayReservation = reservationRepository.findByBookingReference(stayReference).orElseThrow();
        confirmReservation(adminToken, stayReference);
        runLifecycle(adminToken, stayReference);

        mockMvc.perform(post("/api/v1/reviews")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "reservationId": %d,
                                  "rating": 6,
                                  "comment": "Too high"
                                }
                                """.formatted(stayReservation.getId())))
                .andExpect(status().isBadRequest());

        MvcResult reviewResult = mockMvc.perform(post("/api/v1/reviews")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "reservationId": %d,
                                  "rating": 4,
                                  "comment": "Good stay"
                                }
                                """.formatted(stayReservation.getId())))
                .andExpect(status().isCreated())
                .andReturn();
        long reviewId = json(reviewResult).path("data").path("id").asLong();

        mockMvc.perform(get("/api/v1/me/reservations/DOES-NOT-EXIST")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isNotFound());

        MvcResult notification = mockMvc.perform(get("/api/v1/notifications")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isOk())
                .andReturn();
        long notificationId = json(notification).path("data").path("items").get(0).path("id").asLong();

        mockMvc.perform(patch("/api/v1/notifications/" + notificationId + "/read")
                        .header(HttpHeaders.AUTHORIZATION, bearer(otherToken)))
                .andExpect(status().isNotFound());

        mockMvc.perform(post("/api/v1/staff/reviews/" + reviewId + "/publish")
                        .header(HttpHeaders.AUTHORIZATION, bearer(customerToken)))
                .andExpect(status().isForbidden());
    }

    private Session registerVerifyAndLoginCustomer() throws Exception {
        String email = "workflow.customer-" + UUID.randomUUID() + "@example.com";
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "fullName": "Workflow Customer",
                                  "email": "%s",
                                  "phone": "+85512345678",
                                  "password": "Password1!"
                                }
                                """.formatted(email)))
                .andExpect(status().isOk());

        ArgumentCaptor<String> linkCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService, atLeastOnce()).sendVerificationEmail(eq(email), org.mockito.ArgumentMatchers.anyString(), linkCaptor.capture());
        String verificationToken = tokenFrom(linkCaptor.getValue());

        mockMvc.perform(post("/api/v1/auth/verify-email")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"token\":\"" + verificationToken + "\"}"))
                .andExpect(status().isOk());

        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"" + email + "\",\"password\":\"Password1!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andReturn();
        return new Session(email, json(loginResult).path("data").path("accessToken").asText());
    }

    private String createReservation(String token, Long roomTypeId, LocalDate checkInDate, LocalDate checkOutDate) throws Exception {
        MvcResult result = mockMvc.perform(post("/api/v1/reservations")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(reservationBody(roomTypeId, checkInDate, checkOutDate)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.bookingReference").isNotEmpty())
                .andReturn();
        return json(result).path("data").path("bookingReference").asText();
    }

    private String reservationBody(Long roomTypeId, LocalDate checkInDate, LocalDate checkOutDate) {
        return """
                {
                  "roomTypeId": %d,
                  "checkInDate": "%s",
                  "checkOutDate": "%s",
                  "adults": 1,
                  "children": 0,
                  "roomQuantity": 1,
                  "guest": {
                    "fullName": "Workflow Guest",
                    "email": "guest-%s@example.com",
                    "phone": "+85512345678"
                  },
                  "specialRequests": "Quiet floor",
                  "idempotencyKey": "%s"
                }
                """.formatted(
                roomTypeId,
                checkInDate,
                checkOutDate,
                UUID.randomUUID(),
                UUID.randomUUID()
        );
    }

    private void confirmReservation(String adminToken, String bookingReference) throws Exception {
        mockMvc.perform(post("/api/v1/reservations/" + bookingReference + "/confirm")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));
    }

    private long payBySimulation(String token, String bookingReference, BigDecimal amount) throws Exception {
        MvcResult intent = mockMvc.perform(post("/api/v1/payments/simulated/initiate")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bookingReference": "%s",
                                  "amount": %s,
                                  "paymentType": "BALANCE",
                                  "idempotencyKey": "%s"
                                }
                                """.formatted(bookingReference, amount.toPlainString(), UUID.randomUUID())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.paymentId").exists())
                .andExpect(jsonPath("$.data.simulationReference").isNotEmpty())
                .andReturn();

        JsonNode data = json(intent).path("data");
        long paymentId = data.path("paymentId").asLong();
        mockMvc.perform(post("/api/v1/payments/simulated/" + paymentId + "/settle")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"simulationReference\":\"" + data.path("simulationReference").asText() + "\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("SUCCESSFUL"));
        return paymentId;
    }

    private void runLifecycle(String adminToken, String bookingReference) throws Exception {
        mockMvc.perform(post("/api/v1/reservations/" + bookingReference + "/check-in")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reservation.status").value("CHECKED_IN"));

        Reservation reservation = reservationRepository.findByBookingReference(bookingReference).orElseThrow();
        payBySimulation(adminToken, bookingReference, reservation.getTotalAmount());

        mockMvc.perform(post("/api/v1/reservations/" + bookingReference + "/check-out")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reservation.status").value("CHECKED_OUT"));

        mockMvc.perform(post("/api/v1/reservations/" + bookingReference + "/complete")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("COMPLETED"));
    }

    private User user(String prefix, UserRole role, StaffDuty duty) {
        User user = new User();
        user.setFullName(prefix);
        user.setEmail(prefix + "-" + UUID.randomUUID() + "@example.com");
        user.setPhone("+85512345678");
        user.setPasswordHash(passwordEncoder.encode("Password1!"));
        user.setRole(role);
        user.setStaffDuty(duty);
        user.setActive(true);
        user.setEmailVerified(true);
        return userRepository.save(user);
    }

    private Hotel hotel() {
        return hotelRepository.findFirstBySingletonKeyOrderByIdAsc(1).orElseGet(() -> {
            Hotel hotel = new Hotel();
            hotel.setSingletonKey(1);
            hotel.setHotelName("Workflow Test Hotel");
            hotel.setAddress("1 Main Street");
            hotel.setCity("Phnom Penh");
            hotel.setCountry("Cambodia");
            hotel.setPhone("+85512345678");
            hotel.setEmail("workflow@example.com");
            return hotelRepository.save(hotel);
        });
    }

    private RoomType roomTypeWithRooms() {
        RoomType roomType = new RoomType();
        roomType.setName("Workflow Type " + UUID.randomUUID());
        roomType.setCategory(RoomTypeCategory.STANDARD);
        roomType.setBasePrice(new BigDecimal("100.00"));
        roomType.setMaxOccupancy(2);
        roomType.setActive(true);
        RoomType saved = roomTypeRepository.save(roomType);

        for (int i = 0; i < 6; i++) {
            Room room = new Room();
            room.setRoomType(saved);
            room.setRoomNumber(saved.getId() + "-WF-" + i);
            room.setStatus(RoomStatus.READY);
            room.setActive(true);
            roomRepository.save(room);
        }
        return saved;
    }

    private String token(User user) {
        return jwtService.generateAccessToken(new CustomUserDetails(user), Map.of());
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private String tokenFrom(String link) {
        int index = link.indexOf("token=");
        assertThat(index).isGreaterThanOrEqualTo(0);
        return link.substring(index + "token=".length());
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(new String(result.getResponse().getContentAsByteArray(), StandardCharsets.UTF_8));
    }

    private record Session(String email, String token) {
    }
}
