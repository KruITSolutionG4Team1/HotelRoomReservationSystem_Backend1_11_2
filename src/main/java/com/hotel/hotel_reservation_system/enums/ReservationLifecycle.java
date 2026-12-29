package com.hotel.hotel_reservation_system.enums;

import com.hotel.hotel_reservation_system.exception.ConflictException;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public final class ReservationLifecycle {

    private static final Map<ReservationStatus, Set<ReservationStatus>> ALLOWED_TRANSITIONS =
            new EnumMap<>(ReservationStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(ReservationStatus.PENDING, EnumSet.of(
                ReservationStatus.CONFIRMED,
                ReservationStatus.CANCELED,
                ReservationStatus.EXPIRED
        ));
        ALLOWED_TRANSITIONS.put(ReservationStatus.CONFIRMED, EnumSet.of(
                ReservationStatus.CHECKED_IN,
                ReservationStatus.CANCELED
        ));
        ALLOWED_TRANSITIONS.put(ReservationStatus.CHECKED_IN, EnumSet.of(
                ReservationStatus.CHECKED_OUT
        ));
        ALLOWED_TRANSITIONS.put(ReservationStatus.CHECKED_OUT, EnumSet.of(
                ReservationStatus.COMPLETED
        ));
        ALLOWED_TRANSITIONS.put(ReservationStatus.COMPLETED, EnumSet.noneOf(ReservationStatus.class));
        ALLOWED_TRANSITIONS.put(ReservationStatus.CANCELED, EnumSet.noneOf(ReservationStatus.class));
        ALLOWED_TRANSITIONS.put(ReservationStatus.EXPIRED, EnumSet.noneOf(ReservationStatus.class));
    }

    private ReservationLifecycle() {
    }

    public static boolean canTransition(ReservationStatus from, ReservationStatus to) {
        if (from == null || to == null) {
            return false;
        }
        return ALLOWED_TRANSITIONS.get(from).contains(to);
    }

    public static Set<ReservationStatus> allowedTargets(ReservationStatus from) {
        if (from == null) {
            return EnumSet.noneOf(ReservationStatus.class);
        }
        return Set.copyOf(ALLOWED_TRANSITIONS.get(from));
    }

    public static void assertTransition(ReservationStatus from, ReservationStatus to) {
        if (!canTransition(from, to)) {
            throw new ConflictException(
                    "Invalid reservation status transition: " + from + " -> " + to
            );
        }
    }
}
