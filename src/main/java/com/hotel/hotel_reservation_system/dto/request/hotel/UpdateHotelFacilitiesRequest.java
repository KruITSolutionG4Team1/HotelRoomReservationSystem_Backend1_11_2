package com.hotel.hotel_reservation_system.dto.request.hotel;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
public class UpdateHotelFacilitiesRequest {

    @NotNull(message = "Facility IDs are required")
    private List<@NotNull(message = "Facility ID cannot be null") Long> facilityIds = new ArrayList<>();
}
