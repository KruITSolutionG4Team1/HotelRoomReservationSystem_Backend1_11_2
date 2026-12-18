package com.hotel.hotel_reservation_system.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentStatusFlowTest {

    @Test
    void paymentStatusTransitionsFollowTheWorkflow() {
        assertTrue(PaymentStatus.PENDING.canTransitionTo(PaymentStatus.SUCCESSFUL));
        assertTrue(PaymentStatus.PENDING.canTransitionTo(PaymentStatus.FAILED));
        assertTrue(PaymentStatus.SUCCESSFUL.canTransitionTo(PaymentStatus.PARTIALLY_REFUNDED));
        assertTrue(PaymentStatus.SUCCESSFUL.canTransitionTo(PaymentStatus.REFUNDED));
        assertTrue(PaymentStatus.PARTIALLY_REFUNDED.canTransitionTo(PaymentStatus.REFUNDED));
        assertFalse(PaymentStatus.SUCCESSFUL.canTransitionTo(PaymentStatus.FAILED));
        assertFalse(PaymentStatus.FAILED.canTransitionTo(PaymentStatus.SUCCESSFUL));
        assertFalse(PaymentStatus.REFUNDED.canTransitionTo(PaymentStatus.SUCCESSFUL));
    }

    @Test
    void refundStatusTransitionsFollowTheWorkflow() {
        assertTrue(RefundStatus.PENDING.canTransitionTo(RefundStatus.APPROVED));
        assertTrue(RefundStatus.PENDING.canTransitionTo(RefundStatus.REJECTED));
        assertTrue(RefundStatus.APPROVED.canTransitionTo(RefundStatus.PROCESSED));
        assertFalse(RefundStatus.REJECTED.canTransitionTo(RefundStatus.PROCESSED));
        assertFalse(RefundStatus.PROCESSED.canTransitionTo(RefundStatus.APPROVED));
    }

    @Test
    void collectedAndSimulatedFlagsAreConsistent() {
        assertTrue(PaymentStatus.SUCCESSFUL.isCollected());
        assertTrue(PaymentStatus.PARTIALLY_REFUNDED.isCollected());
        assertFalse(PaymentStatus.PENDING.isCollected());
        assertTrue(PaymentMethod.SIMULATED_ONLINE.isSimulated());
        assertFalse(PaymentMethod.CASH.isSimulated());
    }
}
