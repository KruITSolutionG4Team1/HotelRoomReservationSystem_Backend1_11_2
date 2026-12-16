package com.hotel.hotel_reservation_system.config;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;

@Getter
@Setter
@Component
@Validated
@ConfigurationProperties(prefix = "app.reservation.pricing")
public class ReservationPricingProperties {

    @DecimalMin(value = "0.00")
    @DecimalMax(value = "1.00")
    private BigDecimal taxRate = new BigDecimal("0.10");

    @NotBlank
    @Pattern(regexp = "^[A-Z]{3}$")
    private String currency = "USD";

    @DecimalMin(value = "0.00")
    private BigDecimal serviceFee = BigDecimal.ZERO;

    @DecimalMin(value = "0.00")
    @DecimalMax(value = "1.00")
    private BigDecimal discountRate = BigDecimal.ZERO;
}
