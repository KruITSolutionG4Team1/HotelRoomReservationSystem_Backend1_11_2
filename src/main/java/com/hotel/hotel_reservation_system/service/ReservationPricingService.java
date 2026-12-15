package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationQuoteRequest;
import com.hotel.hotel_reservation_system.dto.response.reservation.PriceBreakdownResponse;

import java.time.LocalDate;

public interface ReservationPricingService {

    PriceBreakdownResponse calculatePrice(
            Long roomTypeId,
            LocalDate checkInDate,
            LocalDate checkOutDate,
            Integer roomQuantity
    );

    PriceBreakdownResponse quote(ReservationQuoteRequest request);
}
