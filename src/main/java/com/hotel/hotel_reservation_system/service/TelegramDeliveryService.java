package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.config.TelegramProperties;
import com.hotel.hotel_reservation_system.enums.TelegramDeliveryStatus;
import com.hotel.hotel_reservation_system.model.Notification;
import com.hotel.hotel_reservation_system.model.TelegramNotification;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.TelegramNotificationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

/**
 * Enqueues and delivers Telegram messages for in-app notifications.
 * Delivery is recorded in {@code telegram_notifications} (PENDING → SENT/FAILED)
 * with bounded retries handled by a scheduled sweep — same outbox idea as the email worker.
 */
@Service
public class TelegramDeliveryService {

    private static final Logger log = LoggerFactory.getLogger(TelegramDeliveryService.class);
    private static final int RETRY_BATCH = 20;
    /** PENDING rows younger than this are left to the immediate after-commit attempt. */
    private static final int RETRY_MIN_AGE_SECONDS = 15;

    private final TelegramProperties properties;
    private final TelegramClient telegramClient;
    private final TelegramNotificationRepository telegramNotificationRepository;

    public TelegramDeliveryService(
            TelegramProperties properties,
            TelegramClient telegramClient,
            TelegramNotificationRepository telegramNotificationRepository
    ) {
        this.properties = properties;
        this.telegramClient = telegramClient;
        this.telegramNotificationRepository = telegramNotificationRepository;
    }

    /**
     * Creates a PENDING delivery row for the notification (when the recipient is linked
     * and has Telegram enabled) and attempts the first send after the current transaction commits.
     * Never throws — Telegram is best-effort and must not break the business flow.
     */
    public void enqueue(Notification notification) {
        try {
            if (!properties.isEnabled() || notification == null) {
                return;
            }
            User user = notification.getUser();
            if (user == null || user.getTelegramChatId() == null || !user.isTelegramNotificationsEnabled()) {
                return;
            }
            TelegramNotification delivery = new TelegramNotification();
            delivery.setNotification(notification);
            delivery.setChatId(user.getTelegramChatId());
            delivery.setDeliveryStatus(TelegramDeliveryStatus.PENDING);
            delivery.setRetryCount(0);
            TelegramNotification saved = telegramNotificationRepository.save(delivery);

            if (TransactionSynchronizationManager.isSynchronizationActive()) {
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                    @Override
                    public void afterCommit() {
                        // Run on a separate thread: repository writes inside afterCommit would
                        // join the already-committed transaction and never reach the database.
                        java.util.concurrent.CompletableFuture.runAsync(() -> attemptSend(saved.getId()));
                    }
                });
            } else {
                attemptSend(saved.getId());
            }
        } catch (RuntimeException e) {
            log.warn("Failed to enqueue Telegram delivery for notification {}: {}",
                    notification == null ? null : notification.getId(), e.getMessage());
        }
    }

    /** Loads the delivery row and attempts a send; safe to call outside a transaction. */
    public void attemptSend(Long telegramNotificationId) {
        try {
            TelegramNotification delivery = telegramNotificationRepository.findById(telegramNotificationId).orElse(null);
            if (delivery == null || delivery.getDeliveryStatus() != TelegramDeliveryStatus.PENDING) {
                return;
            }
            send(delivery);
        } catch (RuntimeException e) {
            log.warn("Telegram delivery {} could not be attempted: {}", telegramNotificationId, e.getMessage());
        }
    }

    private void send(TelegramNotification delivery) {
        Notification notification = delivery.getNotification();
        String text = "StayZen\n" + notification.getTitle() + "\n" + notification.getMessage();
        try {
            long messageId = telegramClient.sendMessage(delivery.getChatId(), text);
            delivery.setTelegramMessageId(messageId);
            delivery.setDeliveryStatus(TelegramDeliveryStatus.SENT);
            delivery.setSentAt(LocalDateTime.now(ZoneOffset.UTC));
            delivery.setErrorMessage(null);
            telegramNotificationRepository.save(delivery);
        } catch (RuntimeException e) {
            int retries = delivery.getRetryCount() == null ? 0 : delivery.getRetryCount();
            delivery.setRetryCount(retries + 1);
            delivery.setErrorMessage(truncate(e.getMessage(), 500));
            if (delivery.getRetryCount() >= properties.getMaxRetries()) {
                delivery.setDeliveryStatus(TelegramDeliveryStatus.FAILED);
                log.warn("Telegram delivery {} marked FAILED after {} attempts: {}",
                        delivery.getId(), delivery.getRetryCount(), e.getMessage());
            }
            telegramNotificationRepository.save(delivery);
        }
    }

    /** Retries stale PENDING deliveries (transient Telegram/network outages). */
    @Scheduled(fixedDelay = 60_000L)
    public void retryPending() {
        if (!properties.isEnabled()) {
            return;
        }
        LocalDateTime cutoff = LocalDateTime.now(ZoneOffset.UTC).minusSeconds(RETRY_MIN_AGE_SECONDS);
        List<TelegramNotification> pending = telegramNotificationRepository
                .findByDeliveryStatusAndCreatedAtBefore(
                        TelegramDeliveryStatus.PENDING, cutoff, PageRequest.of(0, RETRY_BATCH));
        for (TelegramNotification delivery : pending) {
            attemptSend(delivery.getId());
        }
    }

    private static String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
