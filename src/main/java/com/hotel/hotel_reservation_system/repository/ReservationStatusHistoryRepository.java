package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.ReservationStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReservationStatusHistoryRepository extends JpaRepository<ReservationStatusHistory, Long> {
}
