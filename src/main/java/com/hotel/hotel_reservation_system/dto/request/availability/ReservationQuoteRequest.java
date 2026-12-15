package com.hotel.hotel_reservation_system.dto.request.availability;

import java.time.LocalDate;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ReservationQuoteRequest {
    @NotNull(message = "Room type ID is required")
    private Long roomTypeId;
    @NotNull(message = "Check-in date is required")
    private LocalDate checkInDate;
    @NotNull(message = "Check-out date is required")
    private LocalDate checkoutDate;
    @NotNull(message = "Adults count is required")
    @Min(value = 1,message = "Adults must be at least 1")
    private Integer adults =1;

    @Min(value = 0, message = "Children cannot be negative")
    private Integer children =0;
    @NotNull(message = "Room Quantity is required")
    @Min(value=1, message = "Room quantity must be at least 1")
    private Integer roomQuantity =1;
}
