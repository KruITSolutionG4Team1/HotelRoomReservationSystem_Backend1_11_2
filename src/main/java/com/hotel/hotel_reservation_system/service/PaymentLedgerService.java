package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.response.payment.ReservationBalanceResponse;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.model.Reservation;

import java.math.BigDecimal;

public interface PaymentLedgerService {

    ReservationBalanceResponse getBalance(Reservation reservation);

    BigDecimal refundedAmount(Long paymentId);

    BigDecimal processedRefundAmount(Long paymentId);

    BigDecimal reservedRefundAmount(Long paymentId);

    BigDecimal eligibleRefundAmount(Payment payment);
}
