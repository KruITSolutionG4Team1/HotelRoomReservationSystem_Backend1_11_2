package com.hotel.hotel_reservation_system.service;

import java.time.LocalDate;

public interface BookingPolicyService {

    void validateStayDates(LocalDate checkInDate, LocalDate checkOutDate);

    void validateGuestCounts(Integer adults, Integer children);

    void validateRoomQuantity(Integer roomQuantity);

    void validateRoomCapacity(Integer maxOccupancy, Integer adults, Integer children, Integer roomQuantity);
}
