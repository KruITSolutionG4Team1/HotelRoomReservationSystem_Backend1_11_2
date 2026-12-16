package com.hotel.hotel_reservation_system.dto.response.reservation;

import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ReservationTimelineResponse {

    private ReservationStatus status;
    private LocalDateTime changedAt;
    private String changedBy;
    private String reason;
}
