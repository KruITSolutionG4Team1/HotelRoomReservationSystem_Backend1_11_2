package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.reservation.CreateReservationRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationQuoteRequest;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationDetailResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationQuoteResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationResponse;

import com.hotel.hotel_reservation_system.dto.request.reservation.FrontDeskReservationSearchRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskReservationSummaryResponse;
import org.springframework.web.bind.annotation.ModelAttribute;
import com.hotel.hotel_reservation_system.service.ReservationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("isAuthenticated()")
@RequestMapping("/api/v1/reservations")
@RequiredArgsConstructor
@Tag(name = "Reservations", description = "Reservation lifecycle and quote endpoints")
public class ReservationController {

    private static final String OPERATIONAL_STAFF =
            "hasAnyRole('ADMIN','SUPER_ADMIN') or (hasRole('STAFF') and hasAuthority('DUTY_FRONT_DESK'))";

    private final ReservationService reservationService;

    @Operation(summary = "Quote a reservation price")
    @PostMapping("/quote")
    @PreAuthorize("permitAll()")
    public ApiResponse<ReservationQuoteResponse> quote(@Valid @RequestBody ReservationQuoteRequest request) {
        return ApiResponse.success(reservationService.quote(request));
    }

    @Operation(summary = "Create a reservation")
    @PostMapping
    @PreAuthorize("hasAnyRole('CUSTOMER','ADMIN','SUPER_ADMIN') or " + OPERATIONAL_STAFF)
    public ResponseEntity<ApiResponse<ReservationResponse>> create(
            @Valid @RequestBody CreateReservationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Reservation created", reservationService.create(request)));
    }

    @Operation(summary = "Search reservations for front desk")
    @GetMapping
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<PageResponse<FrontDeskReservationSummaryResponse>> searchFrontDesk(@Valid @ModelAttribute FrontDeskReservationSearchRequest request) {
        return ApiResponse.success(reservationService.searchFrontDesk(request));
    }

    @Operation(summary = "Get reservation detail by booking reference")
    @GetMapping("/{bookingReference}")
    @PreAuthorize("hasAnyRole('CUSTOMER','ADMIN','SUPER_ADMIN') "
            + "or (hasRole('STAFF') and hasAnyAuthority('DUTY_FRONT_DESK','DUTY_HOUSEKEEPING'))")
    public ApiResponse<ReservationDetailResponse> findByReference(@PathVariable String bookingReference) {
        return ApiResponse.success(reservationService.findByReference(bookingReference));
    }

    @Operation(summary = "Confirm a pending reservation")
    @PostMapping("/{bookingReference}/confirm")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<ReservationDetailResponse> confirm(@PathVariable String bookingReference) {
        return ApiResponse.success("Reservation confirmed", reservationService.confirm(bookingReference));
    }

    @Operation(summary = "Cancel a reservation")
    @PostMapping("/{bookingReference}/cancel")
    public ApiResponse<ReservationDetailResponse> cancel(@PathVariable String bookingReference) {
        return ApiResponse.success("Reservation canceled", reservationService.cancel(bookingReference));
    }

    @Operation(summary = "Check in a confirmed reservation")
    @PostMapping("/{bookingReference}/check-in")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<ReservationDetailResponse> checkIn(@PathVariable String bookingReference) {
        return ApiResponse.success("Guest checked in", reservationService.checkIn(bookingReference));
    }

    @Operation(summary = "Check out a checked-in reservation")
    @PostMapping("/{bookingReference}/check-out")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<ReservationDetailResponse> checkOut(@PathVariable String bookingReference) {
        return ApiResponse.success("Guest checked out", reservationService.checkOut(bookingReference));
    }

    @Operation(summary = "Complete a checked-out reservation")
    @PostMapping("/{bookingReference}/complete")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<ReservationDetailResponse> complete(@PathVariable String bookingReference) {
        return ApiResponse.success("Reservation completed", reservationService.complete(bookingReference));
    }
}
