package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.EmailVerificationToken;
import com.hotel.hotel_reservation_system.model.User;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, Long> {
    Optional<EmailVerificationToken> findByTokenHashAndUsedFalse(String tokenHash);
    @Modifying
    @Query("update EmailVerificationToken t set t.used = true, t.usedAt = :usedAt where t.user = :user and t.used = false")
    int markAllActiveUsedByUser(@Param("user") User user, @Param("usedAt") LocalDateTime usedAt);

    @Modifying
    @Query("delete from EmailVerificationToken t where t.user = :user")
    int deleteByUser(@Param("user") User user);

    @Modifying
    @Query("delete from EmailVerificationToken t where t.expiresAt < :cutoff or t.used = true")
    int deleteExpiredOrUsed(@Param("cutoff") LocalDateTime cutoff);
}
