package com.hotel.hotel_reservation_system.dto.request.room;

import com.hotel.hotel_reservation_system.dto.request.common.PaginationRequest;
import com.hotel.hotel_reservation_system.enums.RoomStatus;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RoomSearchRequest extends PaginationRequest {

    @Size(max = 30, message = "Room number must not exceed 30 characters")
    private String roomNumber;

    private Long roomTypeId;

    private RoomStatus status;

    private Boolean active;

    private Integer floorNumber;
}
