package com.hotel.hotel_reservation_system.dto.response.reservation;

import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookingCancellationResultResponse {
    private String bookingReference;
    private boolean applied;
    private ReservationStatus status;
    private String cancellationReason;
    private String message;
    private BigDecimal feePercent;
    private BigDecimal feeAmount;
    private boolean refundEligible;
    private String refundNote;
    private MyReservationDetailResponse reservation;
}
