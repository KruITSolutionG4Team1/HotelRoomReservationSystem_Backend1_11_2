package com.hotel.hotel_reservation_system.service.impl;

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

    private static final int MAX_NIGHTS = 30;
    private static final int MAX_ADULTS = 12;
    private static final int MAX_CHILDREN = 10;
    private static final int MAX_GUESTS = 12;
    private static final int MAX_ROOMS = 5;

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
        if (nights > MAX_NIGHTS) {
            throw new BadRequestException("Stay cannot exceed " + MAX_NIGHTS + " nights");
        }
    }

    @Override
    public void validateGuestCounts(Integer adults, Integer children) {
        if (adults == null || adults < 1) {
            throw new BadRequestException("Adults must be at least 1");
        }
        if (adults > MAX_ADULTS) {
            throw new BadRequestException("Adults cannot exceed " + MAX_ADULTS);
        }
        if (children == null || children < 0) {
            throw new BadRequestException("Children cannot be negative");
        }
        if (children > MAX_CHILDREN) {
            throw new BadRequestException("Children cannot exceed " + MAX_CHILDREN);
        }
        if (adults + children > MAX_GUESTS) {
            throw new BadRequestException("Guest count cannot exceed " + MAX_GUESTS);
        }
    }

    @Override
    public void validateRoomQuantity(Integer roomQuantity) {
        if (roomQuantity == null || roomQuantity < 1) {
            throw new BadRequestException("Room quantity must be at least 1");
        }
        if (roomQuantity > MAX_ROOMS) {
            throw new BadRequestException("Room quantity cannot exceed " + MAX_ROOMS);
        }
    }
}
