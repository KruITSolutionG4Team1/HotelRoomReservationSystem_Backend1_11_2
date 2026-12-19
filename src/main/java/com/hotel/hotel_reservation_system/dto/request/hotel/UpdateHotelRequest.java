package com.hotel.hotel_reservation_system.dto.request.hotel;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalTime;

@Getter
@Setter
@NoArgsConstructor
public class UpdateHotelRequest {

    @NotBlank(message = "Hotel name is required")
    @Size(max = 200, message = "Hotel name must not exceed 200 characters")
    private String hotelName;

    @Size(max = 5000, message = "Description must not exceed 5000 characters")
    private String description;

    @Size(max = 500, message = "Address must not exceed 500 characters")
    private String address;

    @Size(max = 100, message = "City must not exceed 100 characters")
    private String city;

    @Size(max = 100, message = "Country must not exceed 100 characters")
    private String country;

    @Size(max = 30, message = "Phone must not exceed 30 characters")
    private String phone;

    @Email(message = "Email must be valid")
    @Size(max = 150, message = "Email must not exceed 150 characters")
    private String email;

    @Size(max = 255, message = "Website must not exceed 255 characters")
    private String website;

    private LocalTime checkInTime;

    private LocalTime checkOutTime;

    @DecimalMin(value = "0.00", message = "Tax rate cannot be negative")
    @DecimalMax(value = "100.00", message = "Tax rate cannot exceed 100")
    private BigDecimal taxRate;

    @Size(max = 5000, message = "Cancellation policy must not exceed 5000 characters")
    private String cancellationPolicy;

    @Size(max = 5000, message = "Payment policy must not exceed 5000 characters")
    private String paymentPolicy;

    @Size(max = 5000, message = "Other policies must not exceed 5000 characters")
    private String otherPolicies;

    @Size(max = 500, message = "Logo URL must not exceed 500 characters")
    private String logoUrl;
}
