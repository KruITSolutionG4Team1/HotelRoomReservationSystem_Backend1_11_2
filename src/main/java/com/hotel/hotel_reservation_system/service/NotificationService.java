package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.notification.ConnectTelegramRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.notification.NotificationResponse;
import com.hotel.hotel_reservation_system.dto.response.notification.TelegramStatusResponse;
import com.hotel.hotel_reservation_system.dto.response.notification.UnreadNotificationCountResponse;
import com.hotel.hotel_reservation_system.enums.NotificationType;
import org.springframework.data.domain.Pageable;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

public interface NotificationService {

    PageResponse<NotificationResponse> getMyNotifications(Boolean read, Pageable pageable);

    UnreadNotificationCountResponse getMyUnreadCount();

    NotificationResponse markAsRead(Long notificationId);

    void markAllAsRead();

    void notifyUser(Long userId, NotificationType type, String title, String message, String relatedEntityType, Long relatedEntityId);

    /** Opens a realtime SSE stream for the authenticated user. */
    SseEmitter openStream();

    TelegramStatusResponse getTelegramStatus();

    TelegramStatusResponse connectTelegram(ConnectTelegramRequest request);

    TelegramStatusResponse disconnectTelegram();
}
