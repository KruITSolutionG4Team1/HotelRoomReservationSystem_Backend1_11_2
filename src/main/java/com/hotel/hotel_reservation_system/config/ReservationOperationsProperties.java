package com.hotel.hotel_reservation_system.config;

import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Getter
@Setter
@Component
@Validated
@ConfigurationProperties(prefix = "app.reservation.operations")
public class ReservationOperationsProperties {

    @Min(1)
    private Integer holdMinutes = 15;

    @Min(1)
    private Long expiryFixedDelayMs = 60000L;

    @Min(1)
    private Integer expiryBatchSize = 200;
}
