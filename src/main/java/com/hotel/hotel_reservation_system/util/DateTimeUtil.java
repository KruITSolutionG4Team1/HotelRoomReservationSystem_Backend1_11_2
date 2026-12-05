package com.hotel.hotel_reservation_system.util;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

public final class DateTimeUtil {

    private DateTimeUtil() {
    }

    public static Instant nowInstant() {
        return Instant.now(Clock.systemUTC());
    }

    public static LocalDateTime nowUtc() {
        return LocalDateTime.ofInstant(nowInstant(), ZoneId.of("UTC"));
    }

    public static LocalDate todayUtc() {
        return nowUtc().toLocalDate();
    }
}
