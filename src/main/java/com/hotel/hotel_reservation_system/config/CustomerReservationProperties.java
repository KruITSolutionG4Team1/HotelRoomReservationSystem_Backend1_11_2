package com.hotel.hotel_reservation_system.config;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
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
@ConfigurationProperties(prefix = "app.customer-reservation")
public class CustomerReservationProperties {

    @Valid
    private Modification modification = new Modification();

    @Valid
    private Cancellation cancellation = new Cancellation();

    @Getter
    @Setter
    public static class Modification {

        @Min(0)
        private Integer cutoffHours = 0;
    }

    @Getter
    @Setter
    public static class Cancellation {

        @Min(0)
        private Integer cutoffHours = 0;

        @DecimalMin("0.00")
        @DecimalMax("100.00")
        private BigDecimal feePercent = BigDecimal.ZERO;
    }
}
