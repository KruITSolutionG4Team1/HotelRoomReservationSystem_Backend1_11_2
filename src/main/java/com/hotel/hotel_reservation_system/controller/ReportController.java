package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.dashboard.StaffSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.report.InventoryReportResponse;
import com.hotel.hotel_reservation_system.dto.response.report.OccupancyReportResponse;
import com.hotel.hotel_reservation_system.dto.response.report.PaymentReportResponse;
import com.hotel.hotel_reservation_system.dto.response.report.RefundReportResponse;
import com.hotel.hotel_reservation_system.dto.response.report.ReservationReportResponse;
import com.hotel.hotel_reservation_system.dto.response.report.RevenueReportResponse;
import com.hotel.hotel_reservation_system.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@RestController
@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
@RequestMapping("/api/v1/reports")
@RequiredArgsConstructor
@Tag(name = "Reports", description = "Financial, operational and occupancy reports for administrators")
public class ReportController {

    private final ReportService reportService;

    @Operation(summary = "Revenue report",
            description = "Net revenue = collected payments (SUCCESSFUL / PARTIALLY_REFUNDED / REFUNDED by paidAt) "
                    + "minus processed refunds (by completedAt). Reservations are NOT counted as revenue.")
    @GetMapping("/revenue")
    public ApiResponse<RevenueReportResponse> getRevenue(
            @Parameter(description = "Inclusive start (ISO date-time)") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @Parameter(description = "Exclusive end (ISO date-time)") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return ApiResponse.success(reportService.getRevenue(from, to));
    }

    @Operation(summary = "Payment summary by status and method", description = "All payments created in the period.")
    @GetMapping("/payments")
    public ApiResponse<PaymentReportResponse> getPayments(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return ApiResponse.success(reportService.getPayments(from, to));
    }

    @Operation(summary = "Refund summary by status", description = "All refund requests created in the period.")
    @GetMapping("/refunds")
    public ApiResponse<RefundReportResponse> getRefunds(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return ApiResponse.success(reportService.getRefunds(from, to));
    }

    @Operation(summary = "Reservation counts by status", description = "Reservations created in the period.")
    @GetMapping("/reservations")
    public ApiResponse<ReservationReportResponse> getReservations(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to) {
        return ApiResponse.success(reportService.getReservations(from, to));
    }

    @Operation(summary = "Room inventory summary", description = "Current room counts by status and per room type.")
    @GetMapping("/inventory")
    public ApiResponse<InventoryReportResponse> getInventory() {
        return ApiResponse.success(reportService.getInventory());
    }

    @Operation(summary = "Current occupancy snapshot", description = "Occupied share of active rooms, overall and per room type.")
    @GetMapping("/occupancy")
    public ApiResponse<OccupancyReportResponse> getOccupancy() {
        return ApiResponse.success(reportService.getOccupancy());
    }

    @Operation(summary = "Staff account summary", description = "Staff counts by role and duty.")
    @GetMapping("/staff")
    public ApiResponse<StaffSummaryResponse> getStaff() {
        return ApiResponse.success(reportService.getStaff());
    }
}
