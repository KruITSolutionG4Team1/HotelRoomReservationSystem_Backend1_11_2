package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.Notification;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface NotificationRepository extends JpaRepository<Notification, Long> {
    Page<Notification> findByUserIdOrderByCreatedAtDesc(Long userId, Pageable pageable);
    Page<Notification> findByUserIdAndReadOrderByCreatedAtDesc(Long userId, boolean read, Pageable pageable);
    Optional<Notification> findByIdAndUserId(Long id,Long userId);
    long countByUserIdAndReadFalse(Long userId);
}
