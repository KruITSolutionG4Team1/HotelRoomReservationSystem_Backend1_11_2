package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.PasswordResetToken;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PasswordResetTokenRepository extends JpaRepository<PasswordResetToken, Long> {
}
