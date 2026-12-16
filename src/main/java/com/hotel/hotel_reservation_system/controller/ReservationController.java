package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.reservation.CreateReservationRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationQuoteRequest;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationDetailResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationQuoteResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationResponse;
import com.hotel.hotel_reservation_system.service.ReservationService;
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
public class ReservationController {

    private static final String OPERATIONAL_STAFF =
            "hasAnyRole('ADMIN','SUPER_ADMIN') or (hasRole('STAFF') and hasAuthority('DUTY_FRONT_DESK'))";

    private final ReservationService reservationService;

    @PostMapping("/quote")
    @PreAuthorize("permitAll()")
    public ApiResponse<ReservationQuoteResponse> quote(@Valid @RequestBody ReservationQuoteRequest request) {
        return ApiResponse.success(reservationService.quote(request));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('CUSTOMER','ADMIN','SUPER_ADMIN') or " + OPERATIONAL_STAFF)
    public ResponseEntity<ApiResponse<ReservationResponse>> create(
            @Valid @RequestBody CreateReservationRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Reservation created", reservationService.create(request)));
    }

    @GetMapping("/{bookingReference}")
    @PreAuthorize("hasAnyRole('CUSTOMER','ADMIN','SUPER_ADMIN') "
            + "or (hasRole('STAFF') and hasAnyAuthority('DUTY_FRONT_DESK','DUTY_HOUSEKEEPING'))")
    public ApiResponse<ReservationDetailResponse> findByReference(@PathVariable String bookingReference) {
        return ApiResponse.success(reservationService.findByReference(bookingReference));
    }

    @PostMapping("/{bookingReference}/confirm")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<ReservationDetailResponse> confirm(@PathVariable String bookingReference) {
        return ApiResponse.success("Reservation confirmed", reservationService.confirm(bookingReference));
    }

    @PostMapping("/{bookingReference}/cancel")
    public ApiResponse<ReservationDetailResponse> cancel(@PathVariable String bookingReference) {
        return ApiResponse.success("Reservation canceled", reservationService.cancel(bookingReference));
    }

    @PostMapping("/{bookingReference}/check-in")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<ReservationDetailResponse> checkIn(@PathVariable String bookingReference) {
        return ApiResponse.success("Guest checked in", reservationService.checkIn(bookingReference));
    }
}
