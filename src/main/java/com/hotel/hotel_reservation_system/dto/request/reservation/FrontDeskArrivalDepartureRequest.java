package com.hotel.hotel_reservation_system.dto.request.reservation;

import com.hotel.hotel_reservation_system.dto.request.common.PaginationRequest;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class FrontDeskArrivalDepartureRequest extends PaginationRequest {
    private LocalDate date;
}
