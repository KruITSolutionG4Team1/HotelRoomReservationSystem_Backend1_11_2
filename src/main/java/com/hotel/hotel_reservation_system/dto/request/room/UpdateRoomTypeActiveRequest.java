package com.hotel.hotel_reservation_system.dto.request.room;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UpdateRoomTypeActiveRequest {

    @NotNull(message = "Active status is required")
    private Boolean active;
}
