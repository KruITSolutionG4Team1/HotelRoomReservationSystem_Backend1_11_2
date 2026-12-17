package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.reservation.CancelReservationRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.UpdateReservationRequest;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.BookingCancellationResultResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.BookingModificationResultResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.MyReservationDetailResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.MyReservationSummaryResponse;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.service.CustomerReservationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/reservations")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER')")
@Tag(name = "Customer Reservations", description = "Customer-owned reservation management endpoints")
public class CustomerReservationController {

    private final CustomerReservationService customerReservationService;

    @Operation(summary = "List my reservations")
    @GetMapping
    public ApiResponse<com.hotel.hotel_reservation_system.dto.response.common.PageResponse<MyReservationSummaryResponse>> getMyReservations(
            @RequestParam(required = false) ReservationStatus status,
            @PageableDefault(size = 10) Pageable pageable
    ) {
        return ApiResponse.success(customerReservationService.getMyReservations(status, pageable));
    }

    @Operation(summary = "Get my reservation detail")
    @GetMapping("/{bookingReference}")
    public ApiResponse<MyReservationDetailResponse> getMyReservation(@PathVariable String bookingReference) {
        return ApiResponse.success(customerReservationService.getMyReservation(bookingReference));
    }

    @Operation(summary = "Preview reservation modification")
    @PostMapping("/{bookingReference}/modification-preview")
    public ApiResponse<BookingModificationResultResponse> previewModification(
            @PathVariable String bookingReference,
            @Valid @RequestBody UpdateReservationRequest request
    ) {
        return ApiResponse.success(customerReservationService.previewModification(bookingReference, request));
    }

    @Operation(summary = "Apply reservation modification")
    @PatchMapping("/{bookingReference}")
    public ApiResponse<BookingModificationResultResponse> modifyReservation(
            @PathVariable String bookingReference,
            @Valid @RequestBody UpdateReservationRequest request
    ) {
        return ApiResponse.success("Reservation modified", customerReservationService.modifyReservation(bookingReference, request));
    }

    @Operation(summary = "Cancel my reservation")
    @PostMapping("/{bookingReference}/cancel")
    public ApiResponse<BookingCancellationResultResponse> cancel(
            @PathVariable String bookingReference,
            @RequestBody(required = false) @Valid CancelReservationRequest request
    ) {
        CancelReservationRequest effective = request == null ? new CancelReservationRequest() : request;
        return ApiResponse.success("Reservation canceled", customerReservationService.cancelMyReservation(bookingReference, effective));
    }
}
