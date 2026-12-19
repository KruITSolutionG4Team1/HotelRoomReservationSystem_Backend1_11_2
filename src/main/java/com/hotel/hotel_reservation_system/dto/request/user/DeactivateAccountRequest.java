package com.hotel.hotel_reservation_system.dto.request.user;

import jakarta.validation.constraints.NotBlank;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class DeactivateAccountRequest {

    @NotBlank(message = "Password is required")
    private String password;
}
