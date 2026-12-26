package com.hotel.hotel_reservation_system.dto.response.system;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class EmailConfigStatusResponse {
    private boolean enabled;
    private boolean configured;
    private String provider;
}
