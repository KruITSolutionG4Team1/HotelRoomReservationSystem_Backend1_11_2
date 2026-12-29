package com.hotel.hotel_reservation_system.config;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Component
@Validated
@ConfigurationProperties(prefix = "app.payment.nlbank")
public class NLBankProperties {

    @NotNull
    private boolean enabled = false;

    @NotBlank
    private String apiUrl = "https://nl-bank.onrender.com";

    private String merchantId = "";

    private String apiKey = "";

    @NotBlank
    private String checkoutOrigin = "https://nl-bank.vercel.app";

    @NotBlank
    private String currency = "USD";

    @NotNull
    private long connectTimeoutMs = 5000;

    @NotNull
    private long readTimeoutMs = 15000;

    @NotNull
    private long pollIntervalMs = 5000;

    @NotNull
    private long pollMaxAgeMs = 1200000;

    public boolean isConfigured() {
        return merchantId != null && !merchantId.isBlank()
                && apiKey != null && !apiKey.isBlank();
    }
}
