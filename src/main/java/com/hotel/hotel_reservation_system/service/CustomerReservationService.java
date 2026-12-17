package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.reservation.CancelReservationRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.UpdateReservationRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.BookingCancellationResultResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.BookingModificationResultResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.MyReservationDetailResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.MyReservationSummaryResponse;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import org.springframework.data.domain.Pageable;

public interface CustomerReservationService {

    PageResponse<MyReservationSummaryResponse> getMyReservations(ReservationStatus status, Pageable pageable);

    MyReservationDetailResponse getMyReservation(String bookingReference);

    BookingModificationResultResponse previewModification(String bookingReference, UpdateReservationRequest request);

    BookingModificationResultResponse modifyReservation(String bookingReference, UpdateReservationRequest request);

    BookingCancellationResultResponse cancelMyReservation(String bookingReference, CancelReservationRequest request);
}
