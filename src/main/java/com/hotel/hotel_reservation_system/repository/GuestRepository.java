package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.Guest;
import org.springframework.data.jpa.repository.JpaRepository;

public interface GuestRepository extends JpaRepository<Guest, Long> {
}
