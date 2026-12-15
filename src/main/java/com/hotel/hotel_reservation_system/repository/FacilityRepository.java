package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.Facility;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FacilityRepository extends JpaRepository<Facility, Long> {

    boolean existsByNameIgnoreCase(String name);

    boolean existsByNameIgnoreCaseAndIdNot(String name, Long id);

    List<Facility> findAllByOrderByNameAsc();

    List<Facility> findByActiveOrderByNameAsc(boolean active);
}
