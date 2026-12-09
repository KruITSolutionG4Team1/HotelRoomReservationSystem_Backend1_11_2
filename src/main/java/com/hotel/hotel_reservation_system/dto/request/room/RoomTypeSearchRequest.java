package com.hotel.hotel_reservation_system.dto.request.room;

import com.hotel.hotel_reservation_system.dto.request.common.PaginationRequest;
import com.hotel.hotel_reservation_system.enums.RoomTypeCategory;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class RoomTypeSearchRequest extends PaginationRequest {

    private Boolean active;

    private RoomTypeCategory category;

    @Size(max = 100, message = "Keyword must not exceed 100 characters")
    private String keyword;
}
