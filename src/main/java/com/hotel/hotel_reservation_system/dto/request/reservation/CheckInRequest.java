package com.hotel.hotel_reservation_system.dto.request.reservation;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CheckInRequest {

    private Long roomId;

    private String notes;
}
