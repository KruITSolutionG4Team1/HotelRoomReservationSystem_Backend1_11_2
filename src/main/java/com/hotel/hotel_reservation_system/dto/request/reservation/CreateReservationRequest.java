package com.hotel.hotel_reservation_system.dto.request.reservation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
public class CreateReservationRequest {

    @NotNull(message = "Room type ID is required")
    private Long roomTypeId;

    @NotNull(message = "Check-in date is required")
    private LocalDate checkInDate;

    @NotNull(message = "Check-out date is required")
    private LocalDate checkOutDate;

    @NotNull(message = "Adults count is required")
    @Min(value = 1, message = "Adults must be at least 1")
    @Max(value = 12, message = "Adults cannot exceed 12")
    private Integer adults = 1;

    @Min(value = 0, message = "Children cannot be negative")
    @Max(value = 10, message = "Children cannot exceed 10")
    private Integer children = 0;

    @NotNull(message = "Room quantity is required")
    @Min(value = 1, message = "Room quantity must be at least 1")
    @Max(value = 5, message = "Room quantity cannot exceed 5")
    private Integer roomQuantity = 1;

    @NotNull(message = "Guest details are required")
    @Valid
    private ReservationGuestRequest guest;

    @Size(max = 1000, message = "Special requests must not exceed 1000 characters")
    private String specialRequests;

    @Pattern(
        regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
        message = "Invalid idempotency key format"
    )
    private String idempotencyKey;
}
