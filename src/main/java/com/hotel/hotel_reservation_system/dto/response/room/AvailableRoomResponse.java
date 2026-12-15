package com.hotel.hotel_reservation_system.dto.response.room;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AvailableRoomResponse {
    private Long roomTypeId;
    private String roomTypeName;
    private boolean roomTypeActive;
    private long totalRooms;
    private long activeRooms;
    private long inactiveRooms;
    private long bookableRooms;
    private long readyRooms;
    private long occupiedRooms;
    private long dirtyRooms;
    private long cleaningRooms;
    private long maintenanceRooms;
}
