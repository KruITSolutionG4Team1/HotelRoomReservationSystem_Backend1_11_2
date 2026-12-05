package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.RoomStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomStatusHistoryRepository extends JpaRepository<RoomStatusHistory, Long> {
}
