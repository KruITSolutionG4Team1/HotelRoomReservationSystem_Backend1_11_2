package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.config.PaymentProperties;
import com.hotel.hotel_reservation_system.enums.SimulationMode;
import com.hotel.hotel_reservation_system.service.PaymentSimulationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Component
@RequiredArgsConstructor
public class SimulatedPaymentServiceImpl implements PaymentSimulationService {

    private final PaymentProperties properties;

    @Override
    public SimulatedPaymentResult authorize(String simulationReference, BigDecimal amount, String currency) {
        if (properties.getSimulationDelayMs() > 0) {
            try {
                Thread.sleep(properties.getSimulationDelayMs());
            } catch (InterruptedException exception) {
                Thread.currentThread().interrupt();
                throw new IllegalStateException("Simulated payment delay was interrupted", exception);
            }
        }

        boolean approved = properties.getSimulationMode() == SimulationMode.APPROVE;
        String message = approved
                ? "Simulated payment approved locally. No real payment gateway was contacted and no card data was stored."
                : "Simulated payment declined locally. No real payment gateway was contacted and no card data was stored.";
        return new SimulatedPaymentResult(
                approved,
                simulationReference,
                LocalDateTime.now(ZoneOffset.UTC),
                message
        );
    }
}
