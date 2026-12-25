package com.hotel.hotel_reservation_system.dto.response.dashboard;

import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.Map;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StaffSummaryResponse {
    private long total;
    private long active;
    private long inactive;
    private Map<UserRole, Long> byRole;
    private Map<StaffDuty, Long> byDuty;
}
