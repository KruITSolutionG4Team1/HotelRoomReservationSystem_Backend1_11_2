
package com.hotel.hotel_reservation_system.model;

import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;

import lombok.Getter;
import lombok.Setter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Entity
@Table(
    name = "email_otp_codes",
    indexes = {
        @Index(name = "idx_email_otp_codes_user_id", columnList = "user_id"),
        @Index(name = "idx_email_otp_codes_code_hash", columnList = "code_hash")
    }
)
@Getter
@Setter
@NoArgsConstructor
public class EmailOtpCode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "code_hash", nullable = false, length = 255)
    private String codeHash;

    @Column(name = "expires_at", nullable = false)
    private LocalDateTime expiresAt;

    @ColumnDefault("0")
    @Column(name = "attempts", nullable = false)
    private int attempts = 0;

    @ColumnDefault("5")
    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts = 5;

    @ColumnDefault("false")
    @Column(name = "is_used", nullable = false)
    private boolean used = false;

    @Column(name = "used_at")
    private LocalDateTime usedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now(ZoneOffset.UTC);
    }
}
