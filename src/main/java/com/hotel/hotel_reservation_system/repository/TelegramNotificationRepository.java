package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.enums.TelegramDeliveryStatus;
import com.hotel.hotel_reservation_system.model.TelegramNotification;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface TelegramNotificationRepository extends JpaRepository<TelegramNotification, Long> {

    List<TelegramNotification> findByDeliveryStatusAndCreatedAtBefore(
            TelegramDeliveryStatus deliveryStatus, LocalDateTime createdAt, Pageable pageable);
}
