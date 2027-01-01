package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.notification.ConnectTelegramRequest;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.notification.NotificationResponse;
import com.hotel.hotel_reservation_system.dto.response.notification.TelegramStatusResponse;
import com.hotel.hotel_reservation_system.dto.response.notification.UnreadNotificationCountResponse;
import com.hotel.hotel_reservation_system.service.NotificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
@RequestMapping("/api/v1/notifications")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
@Tag(name = "Notifications", description = "Authenticated user notification endpoints")
public class NotificationController {

    private final NotificationService notificationService;

    @Operation(summary = "List my notifications")
    @GetMapping
    public ApiResponse<PageResponse<NotificationResponse>> getMyNotifications(
            @RequestParam(required = false) Boolean read,
            @PageableDefault(size = 10) Pageable pageable
    ) {
        return ApiResponse.success(notificationService.getMyNotifications(read, pageable));
    }

    @Operation(summary = "Get my unread notification count")
    @GetMapping("/unread-count")
    public ApiResponse<UnreadNotificationCountResponse> getMyUnreadCount() {
        return ApiResponse.success(notificationService.getMyUnreadCount());
    }

    @Operation(summary = "Mark one notification as read")
    @PatchMapping("/{notificationId}/read")
    public ApiResponse<NotificationResponse> markAsRead(@PathVariable Long notificationId) {
        return ApiResponse.success("Notification marked as read", notificationService.markAsRead(notificationId));
    }

    @Operation(summary = "Mark all notifications as read")
    @PatchMapping("/read-all")
    public ApiResponse<Void> markAllAsRead() {
        notificationService.markAllAsRead();
        return ApiResponse.success("All notifications marked as read", null);
    }

    @Operation(summary = "Realtime notification stream (SSE)",
            description = "Server-Sent Events stream. Connect with an authenticated GET; "
                    + "events: `connected` (on open), `notification` (JSON NotificationResponse payload). "
                    + "Send the JWT via the Authorization header (use fetch + ReadableStream, not EventSource).")
    @GetMapping("/stream")
    public SseEmitter stream() {
        return notificationService.openStream();
    }

    @Operation(summary = "Get my Telegram notification settings")
    @GetMapping("/telegram")
    public ApiResponse<TelegramStatusResponse> getTelegramStatus() {
        return ApiResponse.success(notificationService.getTelegramStatus());
    }

    @Operation(summary = "Link my Telegram chat for notifications",
            description = "chatId is the numeric id of the user's chat with the bot (e.g. from @userinfobot).")
    @PostMapping("/telegram")
    public ApiResponse<TelegramStatusResponse> connectTelegram(@RequestBody ConnectTelegramRequest request) {
        return ApiResponse.success("Telegram linked", notificationService.connectTelegram(request));
    }

    @Operation(summary = "Unlink my Telegram chat")
    @DeleteMapping("/telegram")
    public ApiResponse<TelegramStatusResponse> disconnectTelegram() {
        return ApiResponse.success("Telegram unlinked", notificationService.disconnectTelegram());
    }
}
