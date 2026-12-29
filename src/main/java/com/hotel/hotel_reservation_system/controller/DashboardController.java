package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.dashboard.DashboardSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.dashboard.ReservationSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.dashboard.RoomSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.dashboard.StaffSummaryResponse;
import com.hotel.hotel_reservation_system.service.DashboardService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
@RequestMapping("/api/v1/dashboard")
@RequiredArgsConstructor
@Tag(name = "Admin Dashboard", description = "Hotel operational summaries for administrators")
public class DashboardController {

    private final DashboardService dashboardService;

    @Operation(summary = "Full operational snapshot: rooms, staff, reservations, requests")
    @GetMapping("/summary")
    public ApiResponse<DashboardSummaryResponse> getSummary() {
        return ApiResponse.success(dashboardService.getSummary());
    }

    @Operation(summary = "Room counts by status")
    @GetMapping("/rooms")
    public ApiResponse<RoomSummaryResponse> getRoomSummary() {
        return ApiResponse.success(dashboardService.getRoomSummary());
    }

    @Operation(summary = "Staff counts by role and duty")
    @GetMapping("/staff")
    public ApiResponse<StaffSummaryResponse> getStaffSummary() {
        return ApiResponse.success(dashboardService.getStaffSummary());
    }

    @Operation(summary = "Reservation counts, today's arrivals/departures, active stays")
    @GetMapping("/reservations")
    public ApiResponse<ReservationSummaryResponse> getReservationSummary() {
        return ApiResponse.success(dashboardService.getReservationSummary());
    }
}
