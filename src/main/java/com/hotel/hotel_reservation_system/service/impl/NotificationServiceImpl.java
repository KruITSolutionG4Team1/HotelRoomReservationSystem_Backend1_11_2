package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.request.notification.ConnectTelegramRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.notification.NotificationResponse;
import com.hotel.hotel_reservation_system.dto.response.notification.TelegramStatusResponse;
import com.hotel.hotel_reservation_system.dto.response.notification.UnreadNotificationCountResponse;
import com.hotel.hotel_reservation_system.enums.NotificationType;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.mapper.NotificationMapper;
import com.hotel.hotel_reservation_system.model.Notification;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.NotificationRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CurrentUserProvider;
import com.hotel.hotel_reservation_system.service.NotificationService;
import com.hotel.hotel_reservation_system.service.SseEmitterRegistry;
import com.hotel.hotel_reservation_system.service.TelegramDeliveryService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class NotificationServiceImpl implements NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationServiceImpl.class);

    private final NotificationRepository notificationRepository;
    private final UserRepository userRepository;
    private final CurrentUserProvider currentUserProvider;
    private final NotificationMapper notificationMapper;
    private final SseEmitterRegistry sseEmitterRegistry;
    private final TelegramDeliveryService telegramDeliveryService;

    @Override
    public PageResponse<NotificationResponse> getMyNotifications(Boolean read, Pageable pageable) {
        Long userId = currentUserId();
        Page<Notification> page = read == null
                ? notificationRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable)
                : notificationRepository.findByUserIdAndReadOrderByCreatedAtDesc(userId, read, pageable);
        return PageResponse.from(page, notificationMapper::toResponse);
    }

    @Override
    public UnreadNotificationCountResponse getMyUnreadCount() {
        return UnreadNotificationCountResponse.builder()
                .unreadCount(notificationRepository.countByUserIdAndReadFalse(currentUserId()))
                .build();
    }

    @Override
    @Transactional
    public NotificationResponse markAsRead(Long notificationId) {
        Notification notification = notificationRepository.findByIdAndUserId(notificationId, currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Notification not found"));
        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(LocalDateTime.now(ZoneOffset.UTC));
            notification = notificationRepository.save(notification);
        }
        return notificationMapper.toResponse(notification);
    }

    @Override
    @Transactional
    public void markAllAsRead() {
        Long userId = currentUserId();
        List<Notification> unread = notificationRepository.findByUserIdAndReadOrderByCreatedAtDesc(userId, false, Pageable.unpaged()).getContent();
        if (unread.isEmpty()) {
            return;
        }
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        for (Notification notification : unread) {
            notification.setRead(true);
            notification.setReadAt(now);
        }
        notificationRepository.saveAll(unread);
    }

    @Override
    @Transactional
    public void notifyUser(Long userId, NotificationType type, String title, String message, String relatedEntityType, Long relatedEntityId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        Notification notification = new Notification();
        notification.setUser(user);
        notification.setType(type == null ? NotificationType.SYSTEM : type);
        notification.setTitle(title);
        notification.setMessage(message);
        notification.setRelatedEntityType(relatedEntityType);
        notification.setRelatedEntityId(relatedEntityId);
        notification.setRead(false);
        Notification saved = notificationRepository.save(notification);

        // Realtime in-app push — best-effort, never breaks the business flow.
        try {
            sseEmitterRegistry.send(userId, "notification", notificationMapper.toResponse(saved));
        } catch (RuntimeException e) {
            log.warn("SSE push failed for user {}: {}", userId, e.getMessage());
        }
        // Telegram delivery — best-effort, recorded with bounded retries.
        telegramDeliveryService.enqueue(saved);
    }

    @Override
    public SseEmitter openStream() {
        return sseEmitterRegistry.register(currentUserId());
    }

    @Override
    public TelegramStatusResponse getTelegramStatus() {
        User user = currentUser();
        return toTelegramStatus(user);
    }

    @Override
    @Transactional
    public TelegramStatusResponse connectTelegram(ConnectTelegramRequest request) {
        User user = currentUser();
        user.setTelegramChatId(request.getChatId());
        user.setTelegramConnectedAt(LocalDateTime.now(ZoneOffset.UTC));
        user.setTelegramNotificationsEnabled(true);
        try {
            userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("This Telegram chat is already linked to another account");
        }
        return toTelegramStatus(user);
    }

    @Override
    @Transactional
    public TelegramStatusResponse disconnectTelegram() {
        User user = currentUser();
        user.setTelegramChatId(null);
        user.setTelegramConnectedAt(null);
        user.setTelegramNotificationsEnabled(false);
        return toTelegramStatus(userRepository.save(user));
    }

    private TelegramStatusResponse toTelegramStatus(User user) {
        return TelegramStatusResponse.builder()
                .connected(user.getTelegramChatId() != null)
                .chatId(user.getTelegramChatId())
                .notificationsEnabled(user.isTelegramNotificationsEnabled())
                .connectedAt(user.getTelegramConnectedAt())
                .build();
    }

    private User currentUser() {
        return userRepository.findById(currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private Long currentUserId() {
        return currentUserProvider.requirePrincipal().getId();
    }
}
