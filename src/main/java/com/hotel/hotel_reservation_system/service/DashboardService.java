package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.response.dashboard.DashboardSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.dashboard.ReservationSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.dashboard.RoomSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.dashboard.StaffSummaryResponse;

public interface DashboardService {

    DashboardSummaryResponse getSummary();

    RoomSummaryResponse getRoomSummary();

    StaffSummaryResponse getStaffSummary();

    ReservationSummaryResponse getReservationSummary();
}
