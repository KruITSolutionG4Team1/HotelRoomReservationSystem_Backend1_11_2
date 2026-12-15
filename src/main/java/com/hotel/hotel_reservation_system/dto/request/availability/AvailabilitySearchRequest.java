package com.hotel.hotel_reservation_system.dto.request.availability;

import com.hotel.hotel_reservation_system.enums.RoomTypeCategory;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class AvailabilitySearchRequest {

    @NotNull(message = "Check-in date is required")
    private LocalDate checkInDate;

    @NotNull(message = "Check-out date is required")
    private LocalDate checkOutDate;

    @NotNull(message = "Adults count is required")
    @Min(value = 1, message = "Adults must be at least 1")
    private Integer adults = 1;

    @Min(value = 0, message = "Children cannot be negative")
    private Integer children = 0;

    @NotNull(message = "Room quantity is required")
    @Min(value = 1, message = "Room quantity must be at least 1")
    private Integer roomQuantity = 1;

    private Long roomTypeId;

    private RoomTypeCategory category;

    @Size(max = 10, message = "At most 10 facility filters are allowed")
    private List<Long> facilityIds;
}
