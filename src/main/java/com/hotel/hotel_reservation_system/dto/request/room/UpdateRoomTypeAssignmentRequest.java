package com.hotel.hotel_reservation_system.dto.request.room;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UpdateRoomTypeAssignmentRequest {

    @NotNull(message = "Room type ID is required")
    private Long roomTypeId;
}
