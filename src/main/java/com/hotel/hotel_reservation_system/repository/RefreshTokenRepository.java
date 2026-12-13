package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.RefreshToken;
import com.hotel.hotel_reservation_system.model.User;

import java.time.LocalDateTime;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface RefreshTokenRepository extends JpaRepository<RefreshToken, Long> {
    Optional<RefreshToken> findByTokenHashAndRevokedFalse(String tokenHash);

    @Modifying
    @Query("update RefreshToken rt set rt.revoked = true, rt.revokedAt = :revokedAt where rt.user = :user and rt.revoked = false")
    int revokeAllActiveByUser(@Param("user") User user, @Param("revokedAt") LocalDateTime revokedAt);

    @Modifying
    @Query("delete from RefreshToken rt where rt.user = :user")
    int deleteByUser(@Param("user") User user);
}
