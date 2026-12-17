package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.config.CustomerReservationProperties;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.repository.PaymentRepository;
import com.hotel.hotel_reservation_system.service.ReservationCancellationPolicy;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class ReservationCancellationPolicyImpl implements ReservationCancellationPolicy {

    private static final Set<ReservationStatus> ELIGIBLE_STATUSES =
            EnumSet.of(ReservationStatus.PENDING, ReservationStatus.CONFIRMED);

    private final CustomerReservationProperties properties;
    private final PaymentRepository paymentRepository;

    @Override
    public CancellationDecision evaluate(Reservation reservation) {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (!ELIGIBLE_STATUSES.contains(reservation.getStatus())) {
            return CancellationDecision.ineligible("Reservation cannot be canceled in its current status");
        }
        if (ReservationCancellationPolicy.isPendingAndExpired(reservation, now)) {
            return CancellationDecision.ineligible("Pending reservation has expired");
        }
        int cutoffHours = properties.getCancellation().getCutoffHours();
        if (cutoffHours > 0 && !ReservationCancellationPolicy.checkInBoundary(reservation).isAfter(now.plusHours(cutoffHours))) {
            return CancellationDecision.ineligible(
                    "Reservation can only be canceled at least " + cutoffHours + " hours before check-in");
        }
        if (!reservation.getCheckInDate().isAfter(now.toLocalDate())) {
            return CancellationDecision.ineligible("Reservation can no longer be canceled");
        }

        BigDecimal feePercent = properties.getCancellation().getFeePercent();
        BigDecimal totalAmount = reservation.getTotalAmount() == null ? BigDecimal.ZERO : reservation.getTotalAmount();
        BigDecimal feeAmount = totalAmount
                .multiply(feePercent)
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        boolean refundEligible = hasSuccessfulPayment(reservation.getId())
                && feeAmount.compareTo(totalAmount) < 0;
        return CancellationDecision.eligible(feePercent, feeAmount, refundEligible);
    }

    private boolean hasSuccessfulPayment(Long reservationId) {
        List<Payment> payments = paymentRepository.findByReservationIdOrderByCreatedAtDesc(reservationId);
        return payments.stream().anyMatch(payment -> payment.getPaymentStatus() == PaymentStatus.SUCCESSFUL);
    }
}
