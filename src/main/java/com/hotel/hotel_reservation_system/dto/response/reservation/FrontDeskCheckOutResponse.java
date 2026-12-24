package com.hotel.hotel_reservation_system.dto.response.reservation;

import com.hotel.hotel_reservation_system.dto.response.payment.ReservationBalanceResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FrontDeskCheckOutResponse {

    private ReservationDetailResponse reservation;
    private FrontDeskStayResponse stay;
    private ReservationBalanceResponse balance;
}
