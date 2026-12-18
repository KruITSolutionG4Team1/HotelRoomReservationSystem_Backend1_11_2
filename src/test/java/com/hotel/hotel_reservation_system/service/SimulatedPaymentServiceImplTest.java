package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.config.PaymentProperties;
import com.hotel.hotel_reservation_system.enums.SimulationMode;
import com.hotel.hotel_reservation_system.service.impl.SimulatedPaymentServiceImpl;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SimulatedPaymentServiceImplTest {

    @Test
    void approveModeApprovesLocally() {
        PaymentProperties properties = properties(SimulationMode.APPROVE, 0);
        SimulatedPaymentServiceImpl service = new SimulatedPaymentServiceImpl(properties);

        var result = service.authorize("SIM-1", new BigDecimal("10.00"), "USD");

        assertTrue(result.approved());
        assertEquals("SIM-1", result.providerReference());
    }

    @Test
    void declineModeRejectsLocally() {
        PaymentProperties properties = properties(SimulationMode.DECLINE, 0);
        SimulatedPaymentServiceImpl service = new SimulatedPaymentServiceImpl(properties);

        var result = service.authorize("SIM-2", new BigDecimal("10.00"), "USD");

        assertFalse(result.approved());
        assertTrue(result.message().contains("declined"));
    }

    @Test
    void configuredDelayIsApplied() {
        PaymentProperties properties = properties(SimulationMode.APPROVE, 2);
        SimulatedPaymentServiceImpl service = new SimulatedPaymentServiceImpl(properties);

        long started = System.currentTimeMillis();
        var result = service.authorize("SIM-3", new BigDecimal("10.00"), "USD");
        long elapsed = System.currentTimeMillis() - started;

        assertTrue(result.approved());
        assertTrue(elapsed >= 2);
    }

    private PaymentProperties properties(SimulationMode mode, long delayMs) {
        PaymentProperties properties = new PaymentProperties();
        properties.setSimulationMode(mode);
        properties.setSimulationDelayMs(delayMs);
        return properties;
    }
}
