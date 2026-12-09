package com.hotel.hotel_reservation_system.dto.request.room;

import java.math.BigDecimal;

import com.hotel.hotel_reservation_system.enums.RoomTypeCategory;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class CreateRoomTypeRequest {

    @NotBlank(message = "Room type name is required")
    @Size(max = 100, message = "Room type name must not exceed 100 characters")
    private String name;

    @NotNull(message = "Room type category is required")
    private RoomTypeCategory category;

    @Size(max = 1000, message = "Description must not exceed 1000 characters")
    private String description;

    @NotNull(message = "Base price is required")
    @DecimalMin(value = "0.00", message = "Base price must be 0 or greater")
    @Digits(integer = 10, fraction = 2, message = "Base price must have up to 10 integer digits and 2 decimal places")
    private BigDecimal basePrice;

    @NotNull(message = "Maximum occupancy is required")
    @Min(value = 1, message = "Maximum occupancy must be at least 1")
    @Max(value = 50, message = "Maximum occupancy cannot exceed 50")
    private Integer maxOccupancy;

    @Size(max = 100, message = "Bed type must not exceed 100 characters")
    private String bedType;

    @DecimalMin(value = "0.01", message = "Room size must be greater than 0")
    @Digits(integer = 6, fraction = 2, message = "Room size must have up to 6 integer digits and 2 decimal places")
    private BigDecimal roomSize;

    private Boolean active = true;
}
