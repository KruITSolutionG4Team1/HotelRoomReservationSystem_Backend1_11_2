package com.hotel.hotel_reservation_system.dto.response.availability;

import com.hotel.hotel_reservation_system.dto.response.reservation.PriceBreakdownResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomTypeResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AvailableRoomTypeResponse {

    private RoomTypeResponse roomType;
    private long availableRooms;
    private PriceBreakdownResponse price;
}
