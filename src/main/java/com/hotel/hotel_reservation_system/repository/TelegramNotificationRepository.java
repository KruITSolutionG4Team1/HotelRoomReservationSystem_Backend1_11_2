package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.TelegramNotification;
import org.springframework.data.jpa.repository.JpaRepository;

public interface TelegramNotificationRepository extends JpaRepository<TelegramNotification, Long> {
}
