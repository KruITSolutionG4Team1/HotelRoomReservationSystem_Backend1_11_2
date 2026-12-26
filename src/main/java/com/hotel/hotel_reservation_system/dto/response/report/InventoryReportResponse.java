package com.hotel.hotel_reservation_system.dto.response.report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;
import java.util.Map;

import com.hotel.hotel_reservation_system.enums.RoomStatus;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InventoryReportResponse {
    private long total;
    private long active;
    private long inactive;
    private Map<RoomStatus, Long> byStatus;
    private List<RoomTypeInventoryRow> byRoomType;

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RoomTypeInventoryRow {
        private String roomTypeName;
        private long total;
        private long active;
        private long inactive;
        private long occupied;
    }
}
