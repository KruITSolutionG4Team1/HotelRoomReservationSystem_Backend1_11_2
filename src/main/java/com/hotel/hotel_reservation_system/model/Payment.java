
package com.hotel.hotel_reservation_system.model;

import com.hotel.hotel_reservation_system.enums.PaymentMethod;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.enums.PaymentType;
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
    name = "payments",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_payments_receipt_number",
            columnNames = "receipt_number"
        ),
        @UniqueConstraint(
            name = "uk_payments_idempotency_key",
            columnNames = "idempotency_key"
        )
    },
    indexes = {
        @Index(
            name = "idx_payments_reservation_status",
            columnList = "reservation_id, payment_status"
        )
    }
)
public class Payment extends AuditableEntity {

    // PRIMARY KEY
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    // RESERVATION RELATIONSHIP
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reservation_id", nullable = false)
    private Reservation reservation;

    // RECEIPT INFORMATION
    @Column(name = "receipt_number", length = 80)
    private String receiptNumber;

    // PAYMENT TYPE
    @Enumerated(EnumType.STRING)
    @Column(
        name = "payment_type",
        nullable = false,
        length = 30
    )
    private PaymentType paymentType;

    // PAYMENT METHOD
    @Enumerated(EnumType.STRING)
    @Column(
        name = "payment_method",
        nullable = false,
        length = 30
    )
    private PaymentMethod paymentMethod;

    // PAYMENT STATUS
    @ColumnDefault("'PENDING'")
    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status", nullable = false, length = 30)
    private PaymentStatus paymentStatus = PaymentStatus.PENDING;

    // PAYMENT AMOUNT
    @Column(
        name = "amount",
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal amount;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency = "USD";

    // TRANSACTION INFORMATION
    @Column(name = "transaction_reference", length = 255)
    private String transactionReference;

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    // NL BANK SANDBOX (hosted checkout URL for the payment intent)
    @Column(name = "nlbank_checkout_url", length = 500)
    private String nlbankCheckoutUrl;

    // STAFF RELATIONSHIPS
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recorded_by")
    private User recordedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "verified_by")
    private User verifiedBy;

    // PAYMENT DATE
    @Column(name = "paid_at")
    private LocalDateTime paidAt;
}
