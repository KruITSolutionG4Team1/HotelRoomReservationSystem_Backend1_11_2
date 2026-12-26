package com.hotel.hotel_reservation_system.dto.response.report;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.util.List;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OccupancyReportResponse {
    private long totalRooms;
    private long activeRooms;
    private long occupiedRooms;
    private BigDecimal occupancyRate;
    private List<RoomTypeOccupancyRow> byRoomType;

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class RoomTypeOccupancyRow {
        private String roomTypeName;
        private long total;
        private long occupied;
        private BigDecimal occupancyRate;
    }
}
