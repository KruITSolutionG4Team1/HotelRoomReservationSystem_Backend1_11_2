package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.availability.AvailabilitySearchRequest;
import com.hotel.hotel_reservation_system.dto.response.availability.AvailabilityInfoResponse;
import com.hotel.hotel_reservation_system.dto.response.availability.AvailabilitySearchResponse;

import java.time.LocalDate;

public interface AvailabilityService {

    AvailabilitySearchResponse search(AvailabilitySearchRequest request);

    AvailabilityInfoResponse getAvailability(
            Long roomTypeId,
            LocalDate checkInDate,
            LocalDate checkOutDate
    );

    AvailabilityInfoResponse getAvailability(
            Long roomTypeId,
            LocalDate checkInDate,
            LocalDate checkOutDate,
            Long excludeReservationId
    );
}
