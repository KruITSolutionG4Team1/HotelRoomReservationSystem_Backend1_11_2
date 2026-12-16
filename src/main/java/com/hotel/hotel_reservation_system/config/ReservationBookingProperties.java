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
@ConfigurationProperties(prefix = "app.reservation.booking")
public class ReservationBookingProperties {

    @Min(1)
    private Integer maxNights = 30;

    @Min(1)
    private Integer maxAdults = 12;

    @Min(0)
    private Integer maxChildren = 10;

    @Min(1)
    private Integer maxGuestsPerBooking = 12;

    @Min(1)
    private Integer maxRoomsPerBooking = 5;
}
