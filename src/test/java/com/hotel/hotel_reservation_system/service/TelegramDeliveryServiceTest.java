package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.config.TelegramProperties;
import com.hotel.hotel_reservation_system.enums.NotificationType;
import com.hotel.hotel_reservation_system.enums.TelegramDeliveryStatus;
import com.hotel.hotel_reservation_system.exception.ServiceUnavailableException;
import com.hotel.hotel_reservation_system.model.Notification;
import com.hotel.hotel_reservation_system.model.TelegramNotification;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.TelegramNotificationRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TelegramDeliveryServiceTest {

    @Mock
    private TelegramClient telegramClient;
    @Mock
    private TelegramNotificationRepository telegramNotificationRepository;

    private TelegramProperties properties;
    private TelegramDeliveryService service;

    @BeforeEach
    void setUp() {
        properties = new TelegramProperties();
        properties.setEnabled(true);
        properties.setBotToken("token");
        properties.setMaxRetries(3);
        service = new TelegramDeliveryService(properties, telegramClient, telegramNotificationRepository);
    }

    @Test
    void enqueueSkipsWhenDisabled() {
        properties.setEnabled(false);

        service.enqueue(notification(linkedUser()));

        verify(telegramNotificationRepository, never()).save(any(TelegramNotification.class));
    }

    @Test
    void enqueueSkipsWhenUserNotLinked() {
        User unlinked = new User();
        unlinked.setId(7L);
        unlinked.setTelegramChatId(null);

        service.enqueue(notification(unlinked));

        verify(telegramNotificationRepository, never()).save(any(TelegramNotification.class));
    }

    @Test
    void enqueueSkipsWhenUserDisabledTelegram() {
        User optedOut = linkedUser();
        optedOut.setTelegramNotificationsEnabled(false);

        service.enqueue(notification(optedOut));

        verify(telegramNotificationRepository, never()).save(any(TelegramNotification.class));
    }

    @Test
    void enqueueSavesPendingRowAndSendsAfterSaveWithoutTransaction() {
        TelegramNotification saved = pendingDelivery();
        when(telegramNotificationRepository.save(any(TelegramNotification.class))).thenReturn(saved);
        when(telegramNotificationRepository.findById(5L)).thenReturn(Optional.of(saved));
        when(telegramClient.sendMessage(eq(42L), any())).thenReturn(987L);

        service.enqueue(notification(linkedUser()));

        verify(telegramClient).sendMessage(eq(42L), any());
        assertThat(saved.getDeliveryStatus()).isEqualTo(TelegramDeliveryStatus.SENT);
        assertThat(saved.getTelegramMessageId()).isEqualTo(987L);
        assertThat(saved.getSentAt()).isNotNull();
        assertThat(saved.getErrorMessage()).isNull();
    }

    @Test
    void failedSendIncrementsRetryAndStaysPending() {
        TelegramNotification saved = pendingDelivery();
        when(telegramNotificationRepository.findById(5L)).thenReturn(Optional.of(saved));
        when(telegramClient.sendMessage(eq(42L), any()))
                .thenThrow(new ServiceUnavailableException("Telegram API call failed"));

        service.attemptSend(5L);

        assertThat(saved.getDeliveryStatus()).isEqualTo(TelegramDeliveryStatus.PENDING);
        assertThat(saved.getRetryCount()).isEqualTo(1);
        assertThat(saved.getErrorMessage()).contains("Telegram API call failed");
    }

    @Test
    void failedSendMarksFailedAfterMaxRetries() {
        TelegramNotification saved = pendingDelivery();
        saved.setRetryCount(2);
        when(telegramNotificationRepository.findById(5L)).thenReturn(Optional.of(saved));
        when(telegramClient.sendMessage(eq(42L), any()))
                .thenThrow(new ServiceUnavailableException("Telegram API call failed"));

        service.attemptSend(5L);

        assertThat(saved.getDeliveryStatus()).isEqualTo(TelegramDeliveryStatus.FAILED);
        assertThat(saved.getRetryCount()).isEqualTo(3);
    }

    @Test
    void attemptSendIgnoresAlreadySentDelivery() {
        TelegramNotification sent = pendingDelivery();
        sent.setDeliveryStatus(TelegramDeliveryStatus.SENT);
        when(telegramNotificationRepository.findById(5L)).thenReturn(Optional.of(sent));

        service.attemptSend(5L);

        verify(telegramClient, never()).sendMessage(any(), any());
    }

    @Test
    void retryPendingDoesNothingWhenDisabled() {
        properties.setEnabled(false);

        service.retryPending();

        verify(telegramNotificationRepository, never())
                .findByDeliveryStatusAndCreatedAtBefore(any(), any(), any());
    }

    private TelegramNotification pendingDelivery() {
        TelegramNotification delivery = new TelegramNotification();
        delivery.setId(5L);
        delivery.setChatId(42L);
        delivery.setDeliveryStatus(TelegramDeliveryStatus.PENDING);
        delivery.setRetryCount(0);
        Notification notification = new Notification();
        notification.setId(11L);
        notification.setTitle("Booking confirmed");
        notification.setMessage("Reservation RS-1 is confirmed");
        delivery.setNotification(notification);
        return delivery;
    }

    private Notification notification(User user) {
        Notification notification = new Notification();
        notification.setId(11L);
        notification.setUser(user);
        notification.setType(NotificationType.RESERVATION);
        notification.setTitle("Booking confirmed");
        notification.setMessage("Reservation RS-1 is confirmed");
        return notification;
    }

    private User linkedUser() {
        User user = new User();
        user.setId(7L);
        user.setTelegramChatId(42L);
        user.setTelegramNotificationsEnabled(true);
        return user;
    }
}
