package com.hotel.hotel_reservation_system.dto.request.facility;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UpdateFacilityActiveRequest {

    @NotNull(message = "Active flag is required")
    private Boolean active;
}
