package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.notification.NotificationResponse;
import com.hotel.hotel_reservation_system.enums.NotificationType;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.mapper.NotificationMapper;
import com.hotel.hotel_reservation_system.model.Notification;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.NotificationRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CurrentUserProvider;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.service.impl.NotificationServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceImplTest {

    @Mock
    private NotificationRepository notificationRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CurrentUserProvider currentUserProvider;
    @Mock
    private NotificationMapper notificationMapper;
    @Mock
    private SseEmitterRegistry sseEmitterRegistry;
    @Mock
    private TelegramDeliveryService telegramDeliveryService;

    @InjectMocks
    private NotificationServiceImpl notificationService;

    @Test
    void getMyNotificationsUsesAuthenticatedUserId() {
        Notification notification = notification(1L, false);
        NotificationResponse response = NotificationResponse.builder().id(1L).build();
        var pageable = PageRequest.of(0, 10);

        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(customer()));
        when(notificationRepository.findByUserIdOrderByCreatedAtDesc(7L, pageable))
                .thenReturn(new PageImpl<>(List.of(notification)));
        when(notificationMapper.toResponse(notification)).thenReturn(response);

        PageResponse<NotificationResponse> result = notificationService.getMyNotifications(null, pageable);

        assertEquals(1, result.getItems().size());
        assertSame(response, result.getItems().getFirst());
        verify(notificationRepository).findByUserIdOrderByCreatedAtDesc(7L, pageable);
    }

    @Test
    void markAsReadRejectsAnotherUsersNotification() {
        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(customer()));
        when(notificationRepository.findByIdAndUserId(1L, 7L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> notificationService.markAsRead(1L));
        verify(notificationRepository, never()).save(any(Notification.class));
    }

    @Test
    void markAsReadSetsReadTimestamp() {
        Notification notification = notification(1L, false);
        NotificationResponse expected = NotificationResponse.builder().id(1L).read(true).build();

        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(customer()));
        when(notificationRepository.findByIdAndUserId(1L, 7L)).thenReturn(Optional.of(notification));
        when(notificationRepository.save(notification)).thenReturn(notification);
        when(notificationMapper.toResponse(notification)).thenReturn(expected);

        assertSame(expected, notificationService.markAsRead(1L));
        assertTrue(notification.isRead());
        assertEquals(LocalDateTime.class, notification.getReadAt().getClass());
    }

    @Test
    void notifyUserCreatesNotificationRecord() {
        when(userRepository.findById(7L)).thenReturn(Optional.of(customer()));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        notificationService.notifyUser(7L, NotificationType.RESERVATION, "Booking confirmed",
                "Reservation RS-TEST is confirmed", "RESERVATION", 100L);

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationRepository).save(captor.capture());
        Notification created = captor.getValue();
        assertEquals(7L, created.getUser().getId());
        assertEquals(NotificationType.RESERVATION, created.getType());
        assertEquals("Booking confirmed", created.getTitle());
        assertEquals("RESERVATION", created.getRelatedEntityType());
        assertEquals(100L, created.getRelatedEntityId());
        assertFalse(created.isRead());
    }

    @Test
    void notifyUserPushesSseAndEnqueuesTelegram() {
        Notification saved = notification(11L, false);
        NotificationResponse response = NotificationResponse.builder().id(11L).title("Booking confirmed").build();
        when(userRepository.findById(7L)).thenReturn(Optional.of(customer()));
        when(notificationRepository.save(any(Notification.class))).thenAnswer(invocation -> {
            Notification created = invocation.getArgument(0);
            saved.setUser(created.getUser());
            return saved;
        });
        when(notificationMapper.toResponse(saved)).thenReturn(response);

        notificationService.notifyUser(7L, NotificationType.RESERVATION, "Booking confirmed",
                "Reservation RS-TEST is confirmed", "RESERVATION", 100L);

        verify(sseEmitterRegistry).send(7L, "notification", response);
        verify(telegramDeliveryService).enqueue(saved);
    }

    @Test
    void openStreamRegistersEmitterForCurrentUser() {
        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(customer()));
        org.springframework.web.servlet.mvc.method.annotation.SseEmitter emitter =
                new org.springframework.web.servlet.mvc.method.annotation.SseEmitter();
        when(sseEmitterRegistry.register(7L)).thenReturn(emitter);

        assertSame(emitter, notificationService.openStream());
        verify(sseEmitterRegistry).register(7L);
    }

    @Test
    void connectTelegramLinksChatToCurrentUser() {
        User user = customer();
        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(user));
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(userRepository.saveAndFlush(user)).thenReturn(user);

        var request = new com.hotel.hotel_reservation_system.dto.request.notification.ConnectTelegramRequest();
        request.setChatId(42L);
        var status = notificationService.connectTelegram(request);

        assertTrue(status.isConnected());
        assertEquals(42L, status.getChatId());
        assertTrue(status.isNotificationsEnabled());
        verify(userRepository).saveAndFlush(user);
    }

    @Test
    void disconnectTelegramClearsChat() {
        User user = customer();
        user.setTelegramChatId(42L);
        user.setTelegramNotificationsEnabled(true);
        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(user));
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);

        var status = notificationService.disconnectTelegram();

        assertFalse(status.isConnected());
        assertNull(status.getChatId());
        assertFalse(status.isNotificationsEnabled());
    }

    private Notification notification(Long id, boolean read) {
        Notification notification = new Notification();
        notification.setId(id);
        notification.setUser(customer());
        notification.setTitle("Title");
        notification.setMessage("Message");
        notification.setType(NotificationType.SYSTEM);
        notification.setRead(read);
        notification.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        return notification;
    }

    private User customer() {
        User user = new User();
        user.setId(7L);
        user.setEmail("customer@example.com");
        user.setRole(UserRole.CUSTOMER);
        return user;
    }
}
