package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.reservation.CreateReservationRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationQuoteRequest;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationDetailResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationQuoteResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationResponse;

import com.hotel.hotel_reservation_system.dto.request.reservation.FrontDeskReservationSearchRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskReservationSummaryResponse;

public interface ReservationService {

    ReservationQuoteResponse quote(ReservationQuoteRequest request);

    ReservationResponse create(CreateReservationRequest request);

    PageResponse<FrontDeskReservationSummaryResponse> searchFrontDesk(FrontDeskReservationSearchRequest request);

    ReservationDetailResponse findByReference(String bookingReference);

    ReservationDetailResponse confirm(String bookingReference);

    ReservationDetailResponse cancel(String bookingReference);

    ReservationDetailResponse checkIn(String bookingReference);

    ReservationDetailResponse checkOut(String bookingReference);

    ReservationDetailResponse complete(String bookingReference);

    void expirePendingReservations();
}
