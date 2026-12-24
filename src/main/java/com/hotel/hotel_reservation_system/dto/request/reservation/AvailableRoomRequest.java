package com.hotel.hotel_reservation_system.dto.request.reservation;

import com.hotel.hotel_reservation_system.dto.request.common.PaginationRequest;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AvailableRoomRequest extends PaginationRequest {
    private Long roomTypeId;
    private String roomNumber;
    private Integer floorNumber;
}
