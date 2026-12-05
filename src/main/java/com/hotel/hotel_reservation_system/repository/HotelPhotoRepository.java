package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.HotelPhoto;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HotelPhotoRepository extends JpaRepository<HotelPhoto, Long> {
}
