package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.response.refund.RefundResponse;
import com.hotel.hotel_reservation_system.enums.RefundStatus;
import com.hotel.hotel_reservation_system.exception.GlobalExceptionHandler;
import com.hotel.hotel_reservation_system.security.JwtAuthenticationFilter;
import com.hotel.hotel_reservation_system.service.RefundService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = RefundController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class RefundControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RefundService refundService;
    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    void submitReturnsCreatedEnvelope() throws Exception {
        when(refundService.submit(any())).thenReturn(refundResponse(RefundStatus.PENDING));

        mockMvc.perform(post("/api/v1/refunds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bookingReference": "RS-20261217-TEST01",
                                  "paymentId": 1,
                                  "amount": 40.00,
                                  "reason": "Customer canceled stay",
                                  "requestKey": "33333333-3333-3333-3333-333333333333"
                                 }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.refundStatus").value("PENDING"));
    }

    @Test
    void submitRejectsInvalidRequest() throws Exception {
        mockMvc.perform(post("/api/v1/refunds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.paymentId").exists());
    }

    @Test
    void submitRejectsMissingRequestKey() throws Exception {
        mockMvc.perform(post("/api/v1/refunds")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "bookingReference": "RS-20261217-TEST01",
                                  "paymentId": 1,
                                  "amount": 40.00,
                                  "reason": "Customer canceled stay"
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.requestKey").exists());
    }

    @Test
    void approveReturnsUpdatedRefund() throws Exception {
        when(refundService.approve(eq(9L), any())).thenReturn(refundResponse(RefundStatus.APPROVED));

        mockMvc.perform(post("/api/v1/refunds/9/approve")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.refundStatus").value("APPROVED"));
    }

    @Test
    void processReturnsProcessedRefund() throws Exception {
        when(refundService.process(eq(9L), any())).thenReturn(refundResponse(RefundStatus.PROCESSED));

        mockMvc.perform(post("/api/v1/refunds/9/process")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"refundReference\":\"BANK-REFUND-1\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.refundStatus").value("PROCESSED"));
    }

    private RefundResponse refundResponse(RefundStatus status) {
        return RefundResponse.builder()
                .id(9L)
                .refundReference("RFND-2026-ABC12345")
                .bookingReference("RS-20261217-TEST01")
                .paymentId(1L)
                .amount(new BigDecimal("40.00"))
                .currency("USD")
                .reason("Customer canceled stay")
                .refundStatus(status)
                .build();
    }
}
