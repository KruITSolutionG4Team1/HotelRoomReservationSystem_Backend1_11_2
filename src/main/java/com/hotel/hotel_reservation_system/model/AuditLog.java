
package com.hotel.hotel_reservation_system.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
    name = "audit_logs",
    indexes = {
        @Index(
            name = "idx_audit_logs_actor_created",
            columnList = "actor_id, created_at"
        ),
        @Index(
            name = "idx_audit_logs_entity",
            columnList = "entity_type, entity_id"
        )
    }
)
public class AuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // User who performed the action
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private User actor;

    // Action performed, e.g. CREATE, UPDATE, DELETE
    @Column(nullable = false, length = 100)
    private String action;

    // Type of entity affected, e.g. RESERVATION, ROOM, USER
    @Column(name = "entity_type", nullable = false, length = 100)
    private String entityType;

    // ID of the affected record
    @Column(name = "entity_id")
    private Long entityId;

    // Previous values before the change
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "old_values", columnDefinition = "JSON")
    private Map<String, Object> oldValues;

    // New values after the change
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "new_values", columnDefinition = "JSON")
    private Map<String, Object> newValues;

    // Additional information about the action
    @Column(columnDefinition = "TEXT")
    private String details;

    // IP address of the user
    @Column(name = "ip_address", length = 45)
    private String ipAddress;

    // Browser or client information
    @Column(name = "user_agent", length = 500)
    private String userAgent;

    // Timestamp of the action
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now(ZoneOffset.UTC);
    }
}
