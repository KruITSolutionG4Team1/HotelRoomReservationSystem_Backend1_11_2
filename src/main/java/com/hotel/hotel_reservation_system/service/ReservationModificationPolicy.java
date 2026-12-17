package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.reservation.UpdateReservationRequest;
import com.hotel.hotel_reservation_system.model.Reservation;

public interface ReservationModificationPolicy {

    boolean isEligible(Reservation reservation, UpdateReservationRequest request);

    String ineligibleReason(Reservation reservation, UpdateReservationRequest request);
}
