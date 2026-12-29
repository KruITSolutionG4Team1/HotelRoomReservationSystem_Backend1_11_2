package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.reservation.AssignRoomRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.AvailableRoomRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.CheckInRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.CheckOutRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.CreateReservationRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationQuoteRequest;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskCheckInResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskCheckOutResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskStayResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationDetailResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationQuoteResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationResponse;
import com.hotel.hotel_reservation_system.dto.request.reservation.FrontDeskReservationSearchRequest;
import com.hotel.hotel_reservation_system.dto.response.room.RoomResponse;
import com.hotel.hotel_reservation_system.service.ReservationService;
import com.hotel.hotel_reservation_system.dto.request.reservation.FrontDeskArrivalDepartureRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskReservationSummaryResponse;
import org.springframework.web.bind.annotation.ModelAttribute;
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

    @Operation(summary = "List expected arrivals for front desk")
    @GetMapping("/arrivals")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<PageResponse<FrontDeskReservationSummaryResponse>> arrivals(@Valid @ModelAttribute FrontDeskArrivalDepartureRequest request) {
        return ApiResponse.success(reservationService.getExpectedArrivals(request));
    }

    @Operation(summary = "List reservations eligible for check-in")
    @GetMapping("/eligible-check-ins")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<PageResponse<FrontDeskReservationSummaryResponse>> eligibleCheckIns(@Valid @ModelAttribute FrontDeskArrivalDepartureRequest request) {
        return ApiResponse.success(reservationService.getEligibleCheckIns(request));
    }

    @Operation(summary = "List active in-house stays")
    @GetMapping("/in-house")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<PageResponse<FrontDeskReservationSummaryResponse>> activeStays(@Valid @ModelAttribute FrontDeskArrivalDepartureRequest request) {
        return ApiResponse.success(reservationService.getActiveStays(request));
    }

    @Operation(summary = "List expected departures for front desk")
    @GetMapping("/departures")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<PageResponse<FrontDeskReservationSummaryResponse>> departures(@Valid @ModelAttribute FrontDeskArrivalDepartureRequest request) {
        return ApiResponse.success(reservationService.getExpectedDepartures(request));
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

    @Operation(summary = "List assignable physical rooms for front desk")
    @GetMapping("/available-rooms")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<PageResponse<RoomResponse>> availableRooms(@Valid @ModelAttribute AvailableRoomRequest request) {
        return ApiResponse.success(reservationService.getAssignableRooms(request));
    }

    @Operation(summary = "Assign a physical room to a confirmed reservation")
    @PostMapping("/{bookingReference}/assign-room")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<FrontDeskStayResponse> assignRoom(
            @PathVariable String bookingReference,
            @Valid @RequestBody AssignRoomRequest request
    ) {
        return ApiResponse.success("Room assigned", reservationService.assignRoom(bookingReference, request));
    }

    @Operation(summary = "View the room assigned to a reservation")
    @GetMapping("/{bookingReference}/stay")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<FrontDeskStayResponse> stay(@PathVariable String bookingReference) {
        return ApiResponse.success(reservationService.getStay(bookingReference));
    }

    @Operation(summary = "Check in a confirmed reservation")
    @PostMapping("/{bookingReference}/check-in")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<FrontDeskCheckInResponse> checkIn(
            @PathVariable String bookingReference,
            @RequestBody(required = false) CheckInRequest request
    ) {
        return ApiResponse.success("Guest checked in", reservationService.checkIn(bookingReference, request));
    }

    @Operation(summary = "Check out a checked-in reservation")
    @PostMapping("/{bookingReference}/check-out")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<FrontDeskCheckOutResponse> checkOut(
            @PathVariable String bookingReference,
            @RequestBody(required = false) CheckOutRequest request
    ) {
        return ApiResponse.success("Guest checked out", reservationService.checkOut(bookingReference, request));
    }

    @Operation(summary = "Complete a checked-out reservation")
    @PostMapping("/{bookingReference}/complete")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<ReservationDetailResponse> complete(@PathVariable String bookingReference) {
        return ApiResponse.success("Reservation completed", reservationService.complete(bookingReference));
    }
}
