package com.hotel.hotel_reservation_system.dto.response.payment;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReservationBalanceResponse {

    private String bookingReference;
    private BigDecimal totalAmount;
    private String currency;
    private BigDecimal paidAmount;
    private BigDecimal refundedAmount;
    private BigDecimal netPaidAmount;
    private BigDecimal outstandingBalance;
    private boolean fullyPaid;
}
