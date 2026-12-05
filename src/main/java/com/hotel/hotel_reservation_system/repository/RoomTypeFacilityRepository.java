package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.RoomTypeFacility;
import com.hotel.hotel_reservation_system.model.RoomTypeFacilityId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RoomTypeFacilityRepository extends JpaRepository<RoomTypeFacility, RoomTypeFacilityId> {
}
