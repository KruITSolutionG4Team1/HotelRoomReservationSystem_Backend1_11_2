package com.hotel.hotel_reservation_system.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "app.telegram")
public class TelegramProperties {
    private boolean enabled = false;
    private String botToken = "";
    private String apiBaseUrl = "https://api.telegram.org";
    private long connectTimeoutMs = 5_000L;
    private long readTimeoutMs = 10_000L;
    /** After this many failed attempts a delivery is marked FAILED. */
    private int maxRetries = 3;
}
