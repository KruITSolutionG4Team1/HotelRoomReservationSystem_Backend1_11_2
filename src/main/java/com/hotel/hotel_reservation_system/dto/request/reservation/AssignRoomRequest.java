package com.hotel.hotel_reservation_system.dto.request.reservation;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AssignRoomRequest {

    @NotNull(message = "roomId is required")
    private Long roomId;

    private String notes;
}
