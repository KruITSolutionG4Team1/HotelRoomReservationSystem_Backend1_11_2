package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.response.payment.ReservationBalanceResponse;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.enums.RefundStatus;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.repository.PaymentRepository;
import com.hotel.hotel_reservation_system.repository.RefundRepository;
import com.hotel.hotel_reservation_system.service.PaymentLedgerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Component
@RequiredArgsConstructor
public class PaymentLedgerServiceImpl implements PaymentLedgerService {

    private static final List<PaymentStatus> COLLECTED_STATUSES = List.of(
            PaymentStatus.SUCCESSFUL,
            PaymentStatus.PARTIALLY_REFUNDED,
            PaymentStatus.REFUNDED
    );
    private static final List<RefundStatus> PROCESSED_STATUSES = List.of(RefundStatus.PROCESSED);
    private static final List<RefundStatus> RESERVED_STATUSES = List.of(
            RefundStatus.PENDING,
            RefundStatus.APPROVED,
            RefundStatus.PROCESSED
    );

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;

    @Override
    public ReservationBalanceResponse getBalance(Reservation reservation) {
        BigDecimal total = normalize(reservation.getTotalAmount());
        BigDecimal collected = normalize(paymentRepository.sumByReservationIdAndStatus(
                reservation.getId(), COLLECTED_STATUSES
        ));
        BigDecimal refunded = normalize(refundRepository.sumByReservationIdAndStatus(
                reservation.getId(), PROCESSED_STATUSES
        ));
        BigDecimal netPaid = collected.subtract(refunded).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        BigDecimal outstanding = total.subtract(netPaid).max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
        return ReservationBalanceResponse.builder()
                .bookingReference(reservation.getBookingReference())
                .totalAmount(total)
                .currency(reservation.getCurrency())
                .paidAmount(collected)
                .refundedAmount(refunded)
                .netPaidAmount(netPaid)
                .outstandingBalance(outstanding)
                .fullyPaid(outstanding.compareTo(BigDecimal.ZERO) == 0)
                .build();
    }

    @Override
    public BigDecimal refundedAmount(Long paymentId) {
        return normalize(refundRepository.sumByPaymentIdAndStatus(paymentId, PROCESSED_STATUSES));
    }

    @Override
    public BigDecimal processedRefundAmount(Long paymentId) {
        return refundedAmount(paymentId);
    }

    @Override
    public BigDecimal reservedRefundAmount(Long paymentId) {
        return normalize(refundRepository.sumByPaymentIdAndStatus(paymentId, RESERVED_STATUSES));
    }

    @Override
    public BigDecimal eligibleRefundAmount(Payment payment) {
        if (payment.getAmount() == null || !payment.getPaymentStatus().isCollected()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }
        BigDecimal reserved = reservedRefundAmount(payment.getId());
        return normalize(payment.getAmount()).subtract(reserved).max(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal normalize(BigDecimal value) {
        return value == null
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : value.setScale(2, RoundingMode.HALF_UP);
    }
}
