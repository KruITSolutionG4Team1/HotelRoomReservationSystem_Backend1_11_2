package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.Hotel;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface HotelRepository extends JpaRepository<Hotel, Long> {

    Optional<Hotel> findFirstBySingletonKeyOrderByIdAsc(Integer singletonKey);
}
