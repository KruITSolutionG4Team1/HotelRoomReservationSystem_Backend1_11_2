package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.Facility;
import org.springframework.data.jpa.repository.JpaRepository;

public interface FacilityRepository extends JpaRepository<Facility, Long> {
}
