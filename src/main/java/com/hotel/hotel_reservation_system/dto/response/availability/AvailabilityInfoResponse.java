package com.hotel.hotel_reservation_system.dto.response.availability;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AvailabilityInfoResponse {

    private Long roomTypeId;
    private LocalDate checkInDate;
    private LocalDate checkOutDate;
    private long eligibleRooms;
    private long blockingRoomQuantity;
    private long availableRooms;
}
