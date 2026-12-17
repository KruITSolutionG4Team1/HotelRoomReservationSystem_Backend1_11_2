package com.hotel.hotel_reservation_system.dto.response.reservation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class BookingModificationResultResponse {
    private String bookingReference;
    private boolean eligible;
    private boolean applied;
    private String message;
    private PriceBreakdownResponse previousPrice;
    private PriceBreakdownResponse newPrice;
    private MyReservationDetailResponse reservation;
}
