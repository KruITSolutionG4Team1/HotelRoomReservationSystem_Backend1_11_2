package com.hotel.hotel_reservation_system.security;

import com.hotel.hotel_reservation_system.exception.TooManyRequestsException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class AuthRateLimiter {

    private final Map<String, Window> windows = new ConcurrentHashMap<>();
    private final int maxAttempts;
    private final long windowMs;

    public AuthRateLimiter(
            @Value("${app.auth.rate-limit.max-attempts:10}") int maxAttempts,
            @Value("${app.auth.rate-limit.window-ms:60000}") long windowMs
    ) {
        this.maxAttempts = maxAttempts;
        this.windowMs = windowMs;
    }

    public void check(String action, String key) {
        if (key == null || key.isBlank()) {
            key = "unknown";
        }
        String bucketKey = action + ":" + key;
        long now = Instant.now().toEpochMilli();
        if (windows.size() > 10_000) {
            windows.entrySet().removeIf(e -> now - e.getValue().windowStartMs >= windowMs);
        }
        Window window = windows.compute(bucketKey, (k, existing) -> {
            if (existing == null || now - existing.windowStartMs >= windowMs) {
                return new Window(now, 1);
            }
            existing.count++;
            return existing;
        });
        if (window.count > maxAttempts) {
            throw new TooManyRequestsException("Too many requests. Please try again later.");
        }
    }

    private static final class Window {
        final long windowStartMs;
        int count;

        private Window(long windowStartMs, int count) {
            this.windowStartMs = windowStartMs;
            this.count = count;
        }
    }
}
