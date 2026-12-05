package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.Room;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomRepository extends JpaRepository<Room, Long> {
}
