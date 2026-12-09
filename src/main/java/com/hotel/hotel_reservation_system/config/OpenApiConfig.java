package com.hotel.hotel_reservation_system.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI hotelReservationOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("Hotel Reservation System API")
                        .version("v1")
                        .description("Room management and backend foundation APIs"));
    }
}
