package com.hotel.hotel_reservation_system.dto.request.reservation;

import jakarta.validation.Valid;
import jakarta.validation.constraints.FutureOrPresent;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
public class UpdateReservationRequest {

    @NotNull(message = "Check-in date is required")
    @FutureOrPresent(message = "Check-in date cannot be in the past")
    private LocalDate checkInDate;

    @NotNull(message = "Check-out date is required")
    @FutureOrPresent(message = "Check-out date cannot be in the past")
    private LocalDate checkOutDate;

    @NotNull(message = "Adults count is required")
    @Min(value = 1, message = "At least 1 adult is required")
    @Max(value = 50, message = "Adults count is too large")
    private Integer adults;

    @NotNull(message = "Children count is required")
    @Min(value = 0, message = "Children count cannot be negative")
    @Max(value = 50, message = "Children count is too large")
    private Integer children;

    @NotNull(message = "Room quantity is required")
    @Min(value = 1, message = "At least 1 room is required")
    @Max(value = 20, message = "Room quantity is too large")
    private Integer roomQuantity;

    private Long roomTypeId;

    @Size(max = 2000, message = "Special requests must not exceed 2000 characters")
    private String specialRequests;

    @Size(max = 1000, message = "Reason must not exceed 1000 characters")
    private String reason;

    @Valid
    private ReservationGuestRequest guest;
}
