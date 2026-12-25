package com.hotel.hotel_reservation_system.dto.response.dashboard;

import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Map;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReservationSummaryResponse {
    private Map<ReservationStatus, Long> byStatus;
    private long todayArrivals;
    private long todayDepartures;
    private long activeStays;
}
