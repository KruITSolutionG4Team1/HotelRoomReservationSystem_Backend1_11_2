package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.config.CustomerReservationProperties;
import com.hotel.hotel_reservation_system.dto.request.reservation.UpdateReservationRequest;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.service.ReservationCancellationPolicy;
import com.hotel.hotel_reservation_system.service.ReservationModificationPolicy;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class ReservationModificationPolicyImpl implements ReservationModificationPolicy {

    private static final Set<ReservationStatus> ELIGIBLE_STATUSES =
            EnumSet.of(ReservationStatus.PENDING, ReservationStatus.CONFIRMED);

    private final CustomerReservationProperties properties;

    @Override
    public boolean isEligible(Reservation reservation, UpdateReservationRequest request) {
        return ineligibleReason(reservation, request) == null;
    }

    @Override
    public String ineligibleReason(Reservation reservation, UpdateReservationRequest request) {
        if (!ELIGIBLE_STATUSES.contains(reservation.getStatus())) {
            return "Reservation cannot be modified in its current status";
        }
        if (reservation.getStatus() == ReservationStatus.PENDING
                && reservation.getPendingExpiresAt() != null
                && !reservation.getPendingExpiresAt().isAfter(LocalDateTime.now(ZoneOffset.UTC))) {
            return "Pending reservation has expired";
        }
        int cutoffHours = properties.getModification().getCutoffHours();
        if (!reservation.getCheckInDate().isAfter(LocalDate.now(ZoneOffset.UTC))) {
            return "Reservation can only be modified before check-in date";
        }
        if (cutoffHours > 0
                && !ReservationCancellationPolicy.checkInBoundary(reservation)
                .isAfter(LocalDateTime.now(ZoneOffset.UTC).plusHours(cutoffHours))) {
            return "Reservation can only be modified at least " + cutoffHours + " hours before check-in";
        }
        return null;
    }
}
