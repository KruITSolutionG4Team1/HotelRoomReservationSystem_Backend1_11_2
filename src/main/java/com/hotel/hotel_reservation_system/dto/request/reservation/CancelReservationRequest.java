package com.hotel.hotel_reservation_system.dto.request.reservation;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class CancelReservationRequest {

    @Size(max = 1000, message = "Cancellation reason must not exceed 1000 characters")
    private String reason;
}
