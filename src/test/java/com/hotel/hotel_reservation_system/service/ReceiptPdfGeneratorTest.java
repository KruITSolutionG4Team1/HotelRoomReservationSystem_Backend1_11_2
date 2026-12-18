package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.response.payment.ReceiptResponse;
import com.hotel.hotel_reservation_system.enums.PaymentMethod;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class ReceiptPdfGeneratorTest {

    private final ReceiptPdfGenerator generator = new ReceiptPdfGenerator();

    @Test
    void generateCreatesStructuredReceiptPdf() {
        byte[] pdf = generator.generate(receipt());

        String content = new String(pdf, StandardCharsets.ISO_8859_1);
        assertThat(pdf).startsWith("%PDF-1.4".getBytes(StandardCharsets.ISO_8859_1));
        assertThat(content)
                .contains("PAYMENT RECEIPT")
                .contains("Contract Hotel")
                .contains("RCPT-2026-TEST01")
                .contains("RS-2026-TEST01")
                .contains("PAID AMOUNT")
                .contains("100.00 USD")
                .contains("SIMULATED TRANSACTION")
                .contains("%%EOF");
    }

    private ReceiptResponse receipt() {
        return ReceiptResponse.builder()
                .receiptNumber("RCPT-2026-TEST01")
                .hotelName("Contract Hotel")
                .hotelAddress("1 Main Street")
                .hotelCity("Phnom Penh")
                .hotelCountry("Cambodia")
                .hotelPhone("+85512345678")
                .hotelEmail("receipts@example.com")
                .bookingReference("RS-2026-TEST01")
                .amount(new BigDecimal("100.00"))
                .currency("USD")
                .paymentMethod(PaymentMethod.SIMULATED_ONLINE)
                .paymentStatus(PaymentStatus.SUCCESSFUL)
                .transactionReference("SIM-TEST")
                .transactionDate(LocalDateTime.of(2026, 12, 18, 10, 15))
                .generatedAt(LocalDateTime.of(2026, 12, 18, 10, 20))
                .simulated(true)
                .build();
    }
}
