package com.hotel.hotel_reservation_system.dto.response.notification;

import com.hotel.hotel_reservation_system.enums.NotificationType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class NotificationResponse {
    private Long id;
    private String title;
    private String message;
    private NotificationType type;
    private String relatedEntityType;
    private Long relatedEntityId;
    private boolean read;
    private LocalDateTime readAt;
    private LocalDateTime createdAt;
}
