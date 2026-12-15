package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.ReservationStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReservationStatusHistoryRepository extends JpaRepository<ReservationStatusHistory, Long> {

    List<ReservationStatusHistory> findByReservationIdOrderByCreatedAtAsc(Long reservationId);
}
