package com.hotel.hotel_reservation_system.dto.response.report;

import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.Map;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReservationReportResponse {
    private LocalDateTime from;
    private LocalDateTime to;
    private long total;
    private Map<ReservationStatus, Long> byStatus;
}
