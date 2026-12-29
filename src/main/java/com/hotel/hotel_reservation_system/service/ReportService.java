package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.response.dashboard.StaffSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.report.InventoryReportResponse;
import com.hotel.hotel_reservation_system.dto.response.report.OccupancyReportResponse;
import com.hotel.hotel_reservation_system.dto.response.report.PaymentReportResponse;
import com.hotel.hotel_reservation_system.dto.response.report.RefundReportResponse;
import com.hotel.hotel_reservation_system.dto.response.report.ReservationReportResponse;
import com.hotel.hotel_reservation_system.dto.response.report.RevenueReportResponse;

import java.time.LocalDateTime;

public interface ReportService {

    RevenueReportResponse getRevenue(LocalDateTime from, LocalDateTime to);

    PaymentReportResponse getPayments(LocalDateTime from, LocalDateTime to);

    RefundReportResponse getRefunds(LocalDateTime from, LocalDateTime to);

    ReservationReportResponse getReservations(LocalDateTime from, LocalDateTime to);

    InventoryReportResponse getInventory();

    OccupancyReportResponse getOccupancy();

    StaffSummaryResponse getStaff();
}
