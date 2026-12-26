package com.hotel.hotel_reservation_system.dto.request.user;

import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UpdateHotelAdminRequest {
    @Size(max = 150)
    private String fullName;

    @Size(max = 30)
    @Pattern(
        regexp = "^[+()\\-\\s0-9]{8,30}$",
        message = "Enter a valid phone number (e.g. 012345678 or +85512345678)"
    )
    private String phone;
}
