package com.hotel.hotel_reservation_system.dto.response.dashboard;

import com.hotel.hotel_reservation_system.enums.RoomStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Map;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoomSummaryResponse {
    private long total;
    private long active;
    private long inactive;
    private Map<RoomStatus, Long> byStatus;
}
