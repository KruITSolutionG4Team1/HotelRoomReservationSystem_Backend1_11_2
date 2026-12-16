package com.hotel.hotel_reservation_system.dto.request.reservation;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ReservationGuestRequest {

    @NotBlank(message = "Guest full name is required")
    @Size(max = 150, message = "Guest full name must not exceed 150 characters")
    private String fullName;

    @NotBlank(message = "Guest email is required")
    @Email(message = "Guest email must be valid")
    @Size(max = 150, message = "Guest email must not exceed 150 characters")
    private String email;

    @NotBlank(message = "Guest phone is required")
    @Size(max = 30, message = "Guest phone must not exceed 30 characters")
    private String phone;
}
