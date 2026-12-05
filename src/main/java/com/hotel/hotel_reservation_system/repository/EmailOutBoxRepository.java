package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.EmailOutBox;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailOutBoxRepository extends JpaRepository<EmailOutBox, Long> {
}
