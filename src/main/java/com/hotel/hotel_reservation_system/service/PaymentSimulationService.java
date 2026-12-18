package com.hotel.hotel_reservation_system.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public interface PaymentSimulationService {

    SimulatedPaymentResult authorize(String simulationReference, BigDecimal amount, String currency);

    record SimulatedPaymentResult(
            boolean approved,
            String providerReference,
            LocalDateTime approvedAt,
            String message
    ) {
    }
}
