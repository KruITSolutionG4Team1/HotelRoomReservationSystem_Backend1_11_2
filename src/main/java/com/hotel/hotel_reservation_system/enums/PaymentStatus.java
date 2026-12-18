package com.hotel.hotel_reservation_system.enums;

import io.swagger.v3.oas.annotations.media.Schema;

import java.util.EnumSet;
import java.util.Set;

@Schema(description = "Payment status. SUCCESSFUL is the internal PAID state.")
public enum PaymentStatus {
    PENDING,
    SUCCESSFUL,
    FAILED,
    CANCELED,
    REVERSED,
    REFUNDED,
    PARTIALLY_REFUNDED;

    private static final Set<PaymentStatus> COLLECTED_STATUSES = EnumSet.of(
            SUCCESSFUL, PARTIALLY_REFUNDED, REFUNDED
    );

    private static final Set<PaymentStatus> TERMINAL_STATUSES = EnumSet.of(
            FAILED, CANCELED, REVERSED, REFUNDED
    );

    public boolean isCollected() {
        return COLLECTED_STATUSES.contains(this);
    }

    public boolean isTerminal() {
        return TERMINAL_STATUSES.contains(this);
    }

    public boolean canTransitionTo(PaymentStatus target) {
        if (target == null || target == this || isTerminal()) {
            return false;
        }
        return switch (this) {
            case PENDING -> target == SUCCESSFUL || target == FAILED || target == CANCELED;
            case SUCCESSFUL -> target == PARTIALLY_REFUNDED || target == REFUNDED || target == REVERSED;
            case PARTIALLY_REFUNDED -> target == PARTIALLY_REFUNDED || target == REFUNDED || target == REVERSED;
            default -> false;
        };
    }
}
