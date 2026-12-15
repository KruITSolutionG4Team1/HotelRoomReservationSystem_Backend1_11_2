
package com.hotel.hotel_reservation_system.enums;

public enum ReservationStatus {
    PENDING,
    CONFIRMED,
    CHECKED_IN,
    CHECKED_OUT,
    CANCELED,
    COMPLETED,
    EXPIRED;
    public boolean blocksInventory() {
        return this == PENDING || this == CONFIRMED || this == CHECKED_IN;
    }
}
