package com.hotel.hotel_reservation_system.model;

import com.hotel.hotel_reservation_system.enums.TelegramDeliveryStatus;
import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
    name = "telegram_notifications",
    indexes = {
        @Index(
            name = "idx_telegram_notifications_delivery_status_created",
            columnList = "delivery_status, created_at"
        ),
        @Index(
            name = "idx_telegram_notifications_chat_created",
            columnList = "chat_id, created_at"
        )
    }
)
public class TelegramNotification extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.EAGER, optional = false)
    @JoinColumn(name = "notification_id", nullable = false)
    private Notification notification;

    @Column(name = "chat_id", nullable = false)
    private Long chatId;

    @Column(name = "telegram_message_id")
    private Long telegramMessageId;

    @ColumnDefault("'PENDING'")
    @Enumerated(EnumType.STRING)
    @Column(name = "delivery_status", nullable = false, length = 30)
    private TelegramDeliveryStatus deliveryStatus = TelegramDeliveryStatus.PENDING;

    @Column(name = "error_message", columnDefinition = "TEXT")
    private String errorMessage;

    @ColumnDefault("0")
    @Column(name = "retry_count", nullable = false)
    private Integer retryCount = 0;

    @Column(name = "sent_at")
    private LocalDateTime sentAt;
}
