package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.config.ReservationBookingProperties;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.service.BookingPolicyService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;

@Service
@RequiredArgsConstructor
public class BookingPolicyServiceImpl implements BookingPolicyService {

    private final ReservationBookingProperties bookingProperties;

    @Override
    public void validateStayDates(LocalDate checkInDate, LocalDate checkOutDate) {
        if (checkInDate == null || checkOutDate == null) {
            throw new BadRequestException("Check-in and check-out dates are required");
        }
        if (checkInDate.isBefore(LocalDate.now(ZoneOffset.UTC))) {
            throw new BadRequestException("Check-in date cannot be in the past");
        }
        if (!checkOutDate.isAfter(checkInDate)) {
            throw new BadRequestException("Check-out date must be after check-in date");
        }
        int nights = (int) ChronoUnit.DAYS.between(checkInDate, checkOutDate);
        if (nights > bookingProperties.getMaxNights()) {
            throw new BadRequestException("Stay cannot exceed " + bookingProperties.getMaxNights() + " nights");
        }
    }

    @Override
    public void validateGuestCounts(Integer adults, Integer children) {
        if (adults == null || adults < 1) {
            throw new BadRequestException("Adults must be at least 1");
        }
        if (adults > bookingProperties.getMaxAdults()) {
            throw new BadRequestException("Adults cannot exceed " + bookingProperties.getMaxAdults());
        }
        if (children == null || children < 0) {
            throw new BadRequestException("Children cannot be negative");
        }
        if (children > bookingProperties.getMaxChildren()) {
            throw new BadRequestException("Children cannot exceed " + bookingProperties.getMaxChildren());
        }
        if (adults + children > bookingProperties.getMaxGuestsPerBooking()) {
            throw new BadRequestException("Guest count cannot exceed " + bookingProperties.getMaxGuestsPerBooking());
        }
    }

    @Override
    public void validateRoomQuantity(Integer roomQuantity) {
        if (roomQuantity == null || roomQuantity < 1) {
            throw new BadRequestException("Room quantity must be at least 1");
        }
        if (roomQuantity > bookingProperties.getMaxRoomsPerBooking()) {
            throw new BadRequestException("Room quantity cannot exceed " + bookingProperties.getMaxRoomsPerBooking());
        }
    }

    @Override
    public void validateRoomCapacity(
            Integer maxOccupancy,
            Integer adults,
            Integer children,
            Integer roomQuantity
    ) {
        validateGuestCounts(adults, children);
        validateRoomQuantity(roomQuantity);
        if (maxOccupancy == null || maxOccupancy < 1) {
            throw new BadRequestException("Room type capacity is not configured");
        }
        if (adults + children > maxOccupancy * roomQuantity) {
            throw new BadRequestException("Guest count exceeds room capacity");
        }
    }
}
