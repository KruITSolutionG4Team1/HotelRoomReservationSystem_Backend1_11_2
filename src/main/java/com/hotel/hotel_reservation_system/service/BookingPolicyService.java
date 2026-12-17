package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.RoomStatus;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

public interface BookingPolicyService {

    void validateStayDates(LocalDate checkInDate, LocalDate checkOutDate);

    void validateGuestCounts(Integer adults, Integer children);

    void validateRoomQuantity(Integer roomQuantity);

    void validateRoomCapacity(Integer maxOccupancy, Integer adults, Integer children, Integer roomQuantity);

    static List<ReservationStatus> blockingReservationStatuses() {
        return Arrays.stream(ReservationStatus.values())
                .filter(ReservationStatus::blocksInventory)
                .toList();
    }

    static List<RoomStatus> blockingRoomStatuses(LocalDate checkInDate) {
        List<RoomStatus> statuses = new ArrayList<>(
                Arrays.stream(RoomStatus.values())
                        .filter(RoomStatus::blocksAvailability)
                        .toList()
        );
        if (!checkInDate.isAfter(LocalDate.now(ZoneOffset.UTC))) {
            statuses.add(RoomStatus.DIRTY);
            statuses.add(RoomStatus.CLEANING);
        }
        return statuses;
    }
}
