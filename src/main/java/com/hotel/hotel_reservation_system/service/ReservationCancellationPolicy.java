package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.model.Reservation;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

public interface ReservationCancellationPolicy {

    CancellationDecision evaluate(Reservation reservation);

    record CancellationDecision(
            boolean eligible,
            String reason,
            BigDecimal feePercent,
            BigDecimal feeAmount,
            boolean refundEligible
    ) {
        public static CancellationDecision eligible(BigDecimal feePercent, BigDecimal feeAmount, boolean refundEligible) {
            return new CancellationDecision(true, null, feePercent, feeAmount, refundEligible);
        }

        public static CancellationDecision ineligible(String reason) {
            return new CancellationDecision(false, reason, null, null, false);
        }
    }

    static LocalDateTime checkInBoundary(Reservation reservation) {
        return reservation.getCheckInDate().atStartOfDay(ZoneOffset.UTC).toLocalDateTime();
    }

    static boolean isPendingAndExpired(Reservation reservation, LocalDateTime now) {
        return reservation.getStatus() == ReservationStatus.PENDING
                && reservation.getPendingExpiresAt() != null
                && !reservation.getPendingExpiresAt().isAfter(now);
    }
}
