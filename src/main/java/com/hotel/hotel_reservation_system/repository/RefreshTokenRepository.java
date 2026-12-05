package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.RefreshToken;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
}
