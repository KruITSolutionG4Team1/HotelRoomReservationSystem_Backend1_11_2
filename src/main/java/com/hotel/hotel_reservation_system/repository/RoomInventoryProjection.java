package com.hotel.hotel_reservation_system.repository;

public interface RoomInventoryProjection {
    Long getRoomTypeId();
    String getRoomTypeName();
    Boolean getRoomTypeActive();
    Long getTotalRooms();
    Long getActiveRooms();
    Long getInactiveRooms();
    Long getReadyRooms();
    Long getOccupiedRooms();
    Long getDirtyRooms();
    Long getCleaningRooms();
    Long getMaintenanceRooms();
}
