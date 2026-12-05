package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.RoomType;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomTypeRepository extends JpaRepository<RoomType, Long> {
}
