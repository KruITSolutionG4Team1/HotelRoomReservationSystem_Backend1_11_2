package com.hotel.hotel_reservation_system.dto.request.room;

import java.util.List;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UpdateRoomTypeFacilitiesRequest {

    @NotNull(message = "Facility IDs are required")
    private List<@NotNull(message = "Facility ID cannot be null") Long> facilityIds;
}
