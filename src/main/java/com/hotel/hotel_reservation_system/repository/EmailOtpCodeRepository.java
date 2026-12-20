package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.EmailOtpCode;
import com.hotel.hotel_reservation_system.model.User;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmailOtpCodeRepository extends JpaRepository<EmailOtpCode, Long> {
    Optional<EmailOtpCode> findFirstByUserAndUsedFalseOrderByCreatedAtDesc(User user);

    @Modifying
    @Query("update EmailOtpCode c set c.used = true, c.usedAt = :usedAt where c.user = :user and c.used = false")
    int markAllActiveUsedByUser(@Param("user") User user, @Param("usedAt") LocalDateTime usedAt);

    @Modifying
    @Query("delete from EmailOtpCode c where c.user = :user")
    int deleteByUser(@Param("user") User user);

    @Modifying
    @Query("delete from EmailOtpCode c where c.expiresAt < :cutoff or c.used = true")
    int deleteExpiredOrUsed(@Param("cutoff") LocalDateTime cutoff);
}
