
package com.hotel.hotel_reservation_system.model;

import com.hotel.hotel_reservation_system.enums.RefundStatus;
import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
    name = "refunds",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_refunds_request_key",
            columnNames = "request_key"
        ),
        @UniqueConstraint(
            name = "uk_refunds_refund_reference",
            columnNames = "refund_reference"
        )
    },
    indexes = {
        @Index(
            name = "idx_refunds_payment_status",
            columnList = "payment_id, refund_status"
        )
    }
)
public class Refund extends AuditableEntity {

    // ==========================================
    // PRIMARY KEY
    // ==========================================

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    // ==========================================
    // PAYMENT RELATIONSHIP
    // ==========================================

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false)
    private Payment payment;

    // ==========================================
    // RESERVATION RELATIONSHIP
    // ==========================================

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reservation_id", nullable = false)
    private Reservation reservation;

    // ==========================================
    // REFUND INFORMATION
    // ==========================================

    @Column(
        name = "amount",
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency = "USD";

    @Column(name = "reason", nullable = false, columnDefinition = "TEXT")
    private String reason;

    // ==========================================
    // REFUND STATUS
    // ==========================================

    @ColumnDefault("'PENDING'")
    @Enumerated(EnumType.STRING)
    @Column(name = "refund_status", nullable = false, length = 30)
    private RefundStatus refundStatus = RefundStatus.PENDING;

    // ==========================================
    // USER RELATIONSHIPS
    // ==========================================

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requested_by", nullable = false)
    private User requestedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    // ==========================================
    // REFUND TRANSACTION INFORMATION
    // ==========================================

    @Column(name = "refund_reference", length = 255)
    private String refundReference;

    @Column(name = "request_key", length = 100)
    private String requestKey;

    // ==========================================
    // REFUND PROCESSING DATES
    // ==========================================

    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}
