package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.EmailVerificationToken;
import org.springframework.data.jpa.repository.JpaRepository;

public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, Long> {
}
