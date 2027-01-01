package com.hotel.hotel_reservation_system.dto.request.notification;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class ConnectTelegramRequest {

    @NotNull(message = "chatId is required")
    @Positive(message = "chatId must be a positive Telegram chat id")
    private Long chatId;
}
