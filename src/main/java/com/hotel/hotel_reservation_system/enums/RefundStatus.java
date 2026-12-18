package com.hotel.hotel_reservation_system.enums;

public enum RefundStatus {
    PENDING,
    APPROVED,
    REJECTED,
    PROCESSED,
    FAILED;

    public boolean canTransitionTo(RefundStatus target) {
        if (target == null || target == this) {
            return false;
        }
        return switch (this) {
            case PENDING -> target == APPROVED || target == REJECTED;
            case APPROVED -> target == PROCESSED || target == FAILED;
            default -> false;
        };
    }
}
