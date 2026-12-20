package com.hotel.hotel_reservation_system.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Getter
@Setter
@Component
@ConfigurationProperties(prefix = "mailgun")
public class MailgunProperties {
    private boolean enabled = false;
    private String apiKey = "";
    private String domain = "";
    private String baseUrl = "https://api.mailgun.net";
    private String from = "";
    private long connectTimeoutMs = 5_000L;
    private long readTimeoutMs = 10_000L;

    public boolean isEnabledAndConfigured() {
        return enabled && !isBlank(apiKey) && !isBlank(domain) && !isBlank(from);
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
