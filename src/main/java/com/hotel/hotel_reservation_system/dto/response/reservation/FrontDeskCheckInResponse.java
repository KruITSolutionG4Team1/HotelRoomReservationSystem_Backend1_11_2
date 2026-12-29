package com.hotel.hotel_reservation_system.dto.response.reservation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FrontDeskCheckInResponse {

    private ReservationDetailResponse reservation;
    private FrontDeskStayResponse stay;
}
