package com.hotel.hotel_reservation_system.enums;

import io.swagger.v3.oas.annotations.media.Schema;

@Schema(description = "CASH, BANK_TRANSFER and SIMULATED_ONLINE are active. KHQR payments are processed through the NL Bank workflow.")
public enum PaymentMethod {
    CASH,
    BANK_TRANSFER,
    SIMULATED_ONLINE,
    KHQR;

    public boolean isSimulated() {
        return this == SIMULATED_ONLINE;
    }
}
