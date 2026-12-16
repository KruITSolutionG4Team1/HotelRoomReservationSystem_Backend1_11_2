package com.hotel.hotel_reservation_system.scheduler;

import com.hotel.hotel_reservation_system.service.ReservationService;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class ReservationExpiryScheduler {

    private final ReservationService reservationService;

    @Scheduled(fixedDelayString = "${app.reservation.operations.expiry-fixed-delay-ms:60000}")
    public void expirePendingReservations() {
        reservationService.expirePendingReservations();
    }
}
