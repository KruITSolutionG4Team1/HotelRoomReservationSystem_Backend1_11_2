package com.hotel.hotel_reservation_system.dto.response.dashboard;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DashboardSummaryResponse {
    private LocalDate date;
    private RoomSummaryResponse rooms;
    private StaffSummaryResponse staff;
    private ReservationSummaryResponse reservations;
    private long guestAccounts;
    private long openServiceRequests;
    private long openCleaningTasks;
}
