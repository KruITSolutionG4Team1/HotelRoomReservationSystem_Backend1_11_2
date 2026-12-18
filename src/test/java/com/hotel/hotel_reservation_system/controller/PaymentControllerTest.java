package com.hotel.hotel_reservation_system.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.PaymentResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.ReceiptResponse;
import com.hotel.hotel_reservation_system.enums.PaymentMethod;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.enums.PaymentType;
import com.hotel.hotel_reservation_system.exception.GlobalExceptionHandler;
import com.hotel.hotel_reservation_system.security.JwtAuthenticationFilter;
import com.hotel.hotel_reservation_system.service.PaymentService;
import com.hotel.hotel_reservation_system.service.ReceiptService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = PaymentController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class PaymentControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @MockitoBean
    private PaymentService paymentService;
    @MockitoBean
    private ReceiptService receiptService;
    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    void recordReturnsCreatedEnvelope() throws Exception {
        when(paymentService.recordPayment(any())).thenReturn(paymentResponse());

        mockMvc.perform(post("/api/v1/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bookingReference": "RS-20261217-TEST01",
                                  "amount": 100.00,
                                  "paymentMethod": "CASH",
                                  "paymentType": "BALANCE",
                                  "idempotencyKey": "11111111-1111-1111-1111-111111111111"
                                 }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.paymentStatus").value("SUCCESSFUL"));
    }

    @Test
    void recordRejectsInvalidRequest() throws Exception {
        mockMvc.perform(post("/api/v1/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errors.bookingReference").exists());
    }

    @Test
    void recordRejectsMissingIdempotencyKey() throws Exception {
        mockMvc.perform(post("/api/v1/payments")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bookingReference": "RS-20261217-TEST01",
                                  "amount": 100.00,
                                  "paymentMethod": "CASH",
                                  "paymentType": "BALANCE"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.idempotencyKey").exists());
    }

    @Test
    void initiateSimulatedRejectsMissingIdempotencyKey() throws Exception {
        mockMvc.perform(post("/api/v1/payments/simulated/initiate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bookingReference": "RS-20261217-TEST01",
                                  "amount": 100.00,
                                  "paymentType": "DEPOSIT"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.idempotencyKey").exists());
    }

    @Test
    void initiateSimulatedReturnsCreatedEnvelope() throws Exception {
        when(paymentService.initiateSimulatedPayment(any())).thenReturn(
                com.hotel.hotel_reservation_system.dto.response.payment.PaymentIntentResponse.builder()
                        .paymentId(2L)
                        .bookingReference("RS-20261217-TEST01")
                        .amount(new BigDecimal("100.00"))
                        .currency("USD")
                        .paymentType(PaymentType.DEPOSIT)
                        .paymentMethod(PaymentMethod.SIMULATED_ONLINE)
                        .paymentStatus(PaymentStatus.PENDING)
                        .simulationReference("SIM-ABC")
                        .simulated(true)
                        .build()
        );

        mockMvc.perform(post("/api/v1/payments/simulated/initiate")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bookingReference": "RS-20261217-TEST01",
                                  "amount": 100.00,
                                  "paymentType": "DEPOSIT",
                                  "idempotencyKey": "22222222-2222-2222-2222-222222222222"
                                 }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.simulated").value(true))
                .andExpect(jsonPath("$.data.paymentStatus").value("PENDING"));
    }

    @Test
    void settleSimulatedReturnsUpdatedPayment() throws Exception {
        when(paymentService.settleSimulatedPayment(eq(2L), any())).thenReturn(paymentResponse());

        mockMvc.perform(post("/api/v1/payments/simulated/2/settle")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"simulationReference\":\"SIM-ABC\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.paymentStatus").value("SUCCESSFUL"));
    }

    @Test
    void settleSimulatedRejectsMissingReference() throws Exception {
        mockMvc.perform(post("/api/v1/payments/simulated/2/settle")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.simulationReference").exists());
    }

    @Test
    void getHistoryReturnsPagedPayments() throws Exception {
        PageResponse<PaymentResponse> page = PageResponse.from(
                new PageImpl<>(List.of(paymentResponse()), PageRequest.of(0, 10), 1)
        );
        when(paymentService.getHistory(eq(null), any())).thenReturn(page);

        mockMvc.perform(get("/api/v1/payments"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].id").value(1))
                .andExpect(jsonPath("$.data.totalItems").value(1));
    }

    @Test
    void getReceiptReturnsReceipt() throws Exception {
        when(receiptService.getByPaymentId(1L)).thenReturn(
                ReceiptResponse.builder()
                        .receiptNumber("RCPT-2026-ABC12345")
                        .bookingReference("RS-20261217-TEST01")
                        .amount(new BigDecimal("100.00"))
                        .currency("USD")
                        .build()
        );

        mockMvc.perform(get("/api/v1/payments/1/receipt"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.receiptNumber").value("RCPT-2026-ABC12345"));
    }

    @Test
    void getReceiptPdfReturnsPdfBytes() throws Exception {
        byte[] pdf = "%PDF-1.4\n".getBytes(StandardCharsets.ISO_8859_1);
        when(receiptService.generatePdfByPaymentId(1L)).thenReturn(pdf);

        mockMvc.perform(get("/api/v1/payments/1/receipt/pdf"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(content().bytes(pdf));
    }

    private PaymentResponse paymentResponse() {
        return PaymentResponse.builder()
                .id(1L)
                .bookingReference("RS-20261217-TEST01")
                .amount(new BigDecimal("100.00"))
                .currency("USD")
                .paymentType(PaymentType.BALANCE)
                .paymentMethod(PaymentMethod.CASH)
                .paymentStatus(PaymentStatus.SUCCESSFUL)
                .receiptNumber("RCPT-2026-ABC12345")
                .build();
    }
}
