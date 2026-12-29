package com.hotel.hotel_reservation_system.enums;

import com.hotel.hotel_reservation_system.exception.ConflictException;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReservationLifecycleTest {

    @Test
    void allowsTheFullHappyPathLifecycle() {
        assertTrue(ReservationLifecycle.canTransition(ReservationStatus.PENDING, ReservationStatus.CONFIRMED));
        assertTrue(ReservationLifecycle.canTransition(ReservationStatus.CONFIRMED, ReservationStatus.CHECKED_IN));
        assertTrue(ReservationLifecycle.canTransition(ReservationStatus.CHECKED_IN, ReservationStatus.CHECKED_OUT));
        assertTrue(ReservationLifecycle.canTransition(ReservationStatus.CHECKED_OUT, ReservationStatus.COMPLETED));
    }

    @Test
    void allowsCancellationAndExpiryFromOpenStates() {
        assertTrue(ReservationLifecycle.canTransition(ReservationStatus.PENDING, ReservationStatus.CANCELED));
        assertTrue(ReservationLifecycle.canTransition(ReservationStatus.PENDING, ReservationStatus.EXPIRED));
        assertTrue(ReservationLifecycle.canTransition(ReservationStatus.CONFIRMED, ReservationStatus.CANCELED));
    }

    @Test
    void rejectsCancellationFromCheckedInOrLaterStates() {
        assertFalse(ReservationLifecycle.canTransition(ReservationStatus.CHECKED_IN, ReservationStatus.CANCELED));
        assertFalse(ReservationLifecycle.canTransition(ReservationStatus.CHECKED_OUT, ReservationStatus.CANCELED));
        assertFalse(ReservationLifecycle.canTransition(ReservationStatus.COMPLETED, ReservationStatus.CANCELED));
    }

    @Test
    void rejectsSkippedAndReversedTransitions() {
        assertFalse(ReservationLifecycle.canTransition(ReservationStatus.PENDING, ReservationStatus.CHECKED_IN));
        assertFalse(ReservationLifecycle.canTransition(ReservationStatus.PENDING, ReservationStatus.CHECKED_OUT));
        assertFalse(ReservationLifecycle.canTransition(ReservationStatus.CONFIRMED, ReservationStatus.CHECKED_OUT));
        assertFalse(ReservationLifecycle.canTransition(ReservationStatus.CHECKED_OUT, ReservationStatus.CONFIRMED));
        assertFalse(ReservationLifecycle.canTransition(ReservationStatus.CHECKED_IN, ReservationStatus.CONFIRMED));
        assertFalse(ReservationLifecycle.canTransition(ReservationStatus.CANCELED, ReservationStatus.CONFIRMED));
        assertFalse(ReservationLifecycle.canTransition(ReservationStatus.EXPIRED, ReservationStatus.CONFIRMED));
        assertFalse(ReservationLifecycle.canTransition(ReservationStatus.COMPLETED, ReservationStatus.PENDING));
    }

    @Test
    void terminalStatesHaveNoOutgoingTransitions() {
        for (ReservationStatus terminal : EnumSet.of(
                ReservationStatus.CANCELED,
                ReservationStatus.EXPIRED,
                ReservationStatus.COMPLETED
        )) {
            for (ReservationStatus target : ReservationStatus.values()) {
                assertFalse(
                        ReservationLifecycle.canTransition(terminal, target),
                        terminal + " -> " + target + " must be rejected"
                );
            }
        }
    }

    @Test
    void rejectsSelfTransitions() {
        for (ReservationStatus status : ReservationStatus.values()) {
            assertFalse(
                    ReservationLifecycle.canTransition(status, status),
                    status + " -> " + status + " must be rejected"
            );
        }
    }

    @Test
    void rejectsNullEndpoints() {
        assertFalse(ReservationLifecycle.canTransition(null, ReservationStatus.CONFIRMED));
        assertFalse(ReservationLifecycle.canTransition(ReservationStatus.PENDING, null));
        assertThrows(ConflictException.class, () -> ReservationLifecycle.assertTransition(null, ReservationStatus.CONFIRMED));
        assertThrows(ConflictException.class, () -> ReservationLifecycle.assertTransition(ReservationStatus.PENDING, null));
    }

    @Test
    void assertTransitionThrowsConflictWithDescriptiveMessage() {
        ConflictException exception = assertThrows(
                ConflictException.class,
                () -> ReservationLifecycle.assertTransition(ReservationStatus.CANCELED, ReservationStatus.CHECKED_IN)
        );
        assertTrue(exception.getMessage().contains("CANCELED -> CHECKED_IN"));
        assertThrows(
                ConflictException.class,
                () -> ReservationLifecycle.assertTransition(ReservationStatus.PENDING, ReservationStatus.PENDING)
        );
    }

    @Test
    void allowedTargetsMatchesTheTransitionTable() {
        assertEqualsSet(
                EnumSet.of(ReservationStatus.CONFIRMED, ReservationStatus.CANCELED, ReservationStatus.EXPIRED),
                ReservationLifecycle.allowedTargets(ReservationStatus.PENDING)
        );
        assertEqualsSet(
                EnumSet.of(ReservationStatus.CHECKED_IN, ReservationStatus.CANCELED),
                ReservationLifecycle.allowedTargets(ReservationStatus.CONFIRMED)
        );
        assertEqualsSet(EnumSet.of(ReservationStatus.CHECKED_OUT),
                ReservationLifecycle.allowedTargets(ReservationStatus.CHECKED_IN));
        assertEqualsSet(EnumSet.of(ReservationStatus.COMPLETED),
                ReservationLifecycle.allowedTargets(ReservationStatus.CHECKED_OUT));
        assertEqualsSet(EnumSet.noneOf(ReservationStatus.class),
                ReservationLifecycle.allowedTargets(ReservationStatus.CANCELED));
        assertEqualsSet(EnumSet.noneOf(ReservationStatus.class),
                ReservationLifecycle.allowedTargets(ReservationStatus.EXPIRED));
        assertEqualsSet(EnumSet.noneOf(ReservationStatus.class),
                ReservationLifecycle.allowedTargets(ReservationStatus.COMPLETED));
    }

    private void assertEqualsSet(Set<ReservationStatus> expected, Set<ReservationStatus> actual) {
        org.junit.jupiter.api.Assertions.assertEquals(expected, actual);
    }
}
