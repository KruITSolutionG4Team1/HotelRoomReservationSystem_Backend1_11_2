package com.hotel.hotel_reservation_system.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "CASH, BANK_TRANSFER and SIMULATED_ONLINE are active. KHQR is retained for future Bakong integration.")
public enum PaymentMethod {
    CASH,
    BANK_TRANSFER,
    SIMULATED_ONLINE,
    KHQR;

    public boolean isSimulated() {
        return this == SIMULATED_ONLINE;
    }
}
