package com.hotel.hotel_reservation_system.dto.response.reservation;

import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReservationPaymentSummaryResponse {
    private Long paymentId;
    private PaymentStatus status;
    private BigDecimal amount;
    private String receiptNumber;
    private LocalDateTime paidAt;
}
