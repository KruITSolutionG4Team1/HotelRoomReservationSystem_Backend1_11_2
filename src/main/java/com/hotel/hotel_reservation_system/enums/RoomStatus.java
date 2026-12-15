package com.hotel.hotel_reservation_system.enums;

public enum RoomStatus {
    READY,
    OCCUPIED,
    DIRTY,
    CLEANING,
    MAINTENANCE;
    public boolean blocksAvailability() {
        return this == MAINTENANCE;
    }
}
