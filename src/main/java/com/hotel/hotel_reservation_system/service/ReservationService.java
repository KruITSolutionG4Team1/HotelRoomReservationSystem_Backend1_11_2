package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.reservation.AssignRoomRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.AvailableRoomRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.CheckInRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.CheckOutRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.CreateReservationRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.FrontDeskArrivalDepartureRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationQuoteRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskCheckInResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskCheckOutResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskReservationSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskStayResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationDetailResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationQuoteResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomResponse;

import com.hotel.hotel_reservation_system.dto.request.reservation.FrontDeskReservationSearchRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskReservationSummaryResponse;

public interface ReservationService {

    ReservationQuoteResponse quote(ReservationQuoteRequest request);

    ReservationResponse create(CreateReservationRequest request);

    PageResponse<FrontDeskReservationSummaryResponse> searchFrontDesk(FrontDeskReservationSearchRequest request);

    ReservationResponse createForStaff(CreateReservationRequest request);

    PageResponse<FrontDeskReservationSummaryResponse> getExpectedArrivals(FrontDeskArrivalDepartureRequest request);
    PageResponse<FrontDeskReservationSummaryResponse> getEligibleCheckIns(FrontDeskArrivalDepartureRequest request);
    PageResponse<FrontDeskReservationSummaryResponse> getActiveStays(FrontDeskArrivalDepartureRequest request);
    PageResponse<FrontDeskReservationSummaryResponse> getExpectedDepartures(FrontDeskArrivalDepartureRequest request);

    PageResponse<RoomResponse> getAssignableRooms(AvailableRoomRequest request);

    FrontDeskStayResponse assignRoom(String bookingReference, AssignRoomRequest request);

    FrontDeskStayResponse getStay(String bookingReference);

    ReservationDetailResponse findByReference(String bookingReference);

    ReservationDetailResponse confirm(String bookingReference);

    ReservationDetailResponse cancel(String bookingReference);

    ReservationDetailResponse checkIn(String bookingReference);

    FrontDeskCheckInResponse checkIn(String bookingReference, CheckInRequest request);

    ReservationDetailResponse checkOut(String bookingReference);

    FrontDeskCheckOutResponse checkOut(String bookingReference, CheckOutRequest request);

    ReservationDetailResponse complete(String bookingReference);

    void expirePendingReservations();
}
