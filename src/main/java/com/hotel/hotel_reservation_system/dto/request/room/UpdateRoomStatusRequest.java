package com.hotel.hotel_reservation_system.dto.request.room;

import com.hotel.hotel_reservation_system.enums.RoomStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UpdateRoomStatusRequest {

    @NotNull(message = "Room status is required")
    private RoomStatus status;

    @Size(max = 1000, message = "Reason must not exceed 1000 characters")
    private String reason;
}
