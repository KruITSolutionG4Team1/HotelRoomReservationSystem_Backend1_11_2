package com.hotel.hotel_reservation_system.dto.response.notification;

import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class TelegramStatusResponse {
    private boolean connected;
    private Long chatId;
    private boolean notificationsEnabled;
    private LocalDateTime connectedAt;
}
