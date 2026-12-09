package com.hotel.hotel_reservation_system.dto.response.room;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoomFacilityResponse {
    private Long id;
    private String name;
    private String icon;
}
