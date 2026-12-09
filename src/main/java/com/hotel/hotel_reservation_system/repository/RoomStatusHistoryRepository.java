package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.RoomStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RoomStatusHistoryRepository extends JpaRepository<RoomStatusHistory, Long> {

    List<RoomStatusHistory> findByRoomIdOrderByCreatedAtDesc(Long roomId);
}
