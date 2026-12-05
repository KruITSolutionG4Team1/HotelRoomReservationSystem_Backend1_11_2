package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.HotelFacility;
import com.hotel.hotel_reservation_system.model.HotelFacilityId;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HotelFacilityRepository extends JpaRepository<HotelFacility, HotelFacilityId> {
}
