package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.response.payment.ReceiptResponse;
import com.hotel.hotel_reservation_system.enums.PaymentMethod;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.exception.GlobalExceptionHandler;
import com.hotel.hotel_reservation_system.security.JwtAuthenticationFilter;
import com.hotel.hotel_reservation_system.service.ReceiptService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ReceiptController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class ReceiptControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private ReceiptService receiptService;
    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    void getByReceiptNumberReturnsReceipt() throws Exception {
        when(receiptService.getByReceiptNumber("RCPT-2026-ABC12345")).thenReturn(receipt());

        mockMvc.perform(get("/api/v1/receipts/RCPT-2026-ABC12345"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.receiptNumber").value("RCPT-2026-ABC12345"));
    }

    @Test
    void getPdfByReceiptNumberReturnsPdfBytes() throws Exception {
        byte[] pdf = "%PDF-1.4\n".getBytes(StandardCharsets.ISO_8859_1);
        when(receiptService.generatePdfByReceiptNumber("RCPT-2026-ABC12345")).thenReturn(pdf);

        mockMvc.perform(get("/api/v1/receipts/RCPT-2026-ABC12345/pdf"))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", "application/pdf"))
                .andExpect(content().bytes(pdf));
    }

    private ReceiptResponse receipt() {
        return ReceiptResponse.builder()
                .receiptNumber("RCPT-2026-ABC12345")
                .hotelName("Test Hotel")
                .bookingReference("RS-20261217-TEST01")
                .amount(new BigDecimal("100.00"))
                .currency("USD")
                .paymentMethod(PaymentMethod.CASH)
                .paymentStatus(PaymentStatus.SUCCESSFUL)
                .build();
    }
}
