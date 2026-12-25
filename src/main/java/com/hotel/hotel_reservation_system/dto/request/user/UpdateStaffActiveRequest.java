package com.hotel.hotel_reservation_system.dto.request.user;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UpdateStaffActiveRequest {

    @NotNull(message = "active flag is required")
    private Boolean active;
}
