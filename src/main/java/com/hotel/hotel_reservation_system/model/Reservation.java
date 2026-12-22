
package com.hotel.hotel_reservation_system.model;

import com.hotel.hotel_reservation_system.enums.ReservationSource;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
    name = "reservations",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_reservations_booking_reference",
            columnNames = "booking_reference"
        ),
        @UniqueConstraint(
            name = "uk_reservations_customer_idempotency",
            columnNames = {"customer_id", "idempotency_key"}
        )
    },
    indexes = {
        @Index(
            name = "idx_reservations_room_dates",
            columnList = "room_type_id, check_in_date, check_out_date"
        ),
        @Index(
            name = "idx_reservations_customer_created",
            columnList = "customer_id, created_at"
        ),
        @Index(
            name = "idx_reservations_status_expiry",
            columnList = "status, pending_expires_at"
        )
    }
)
public class Reservation extends AuditableEntity {

    // ==========================================
    // PRIMARY KEY
    // ==========================================

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ==========================================
    // BOOKING INFORMATION
    // ==========================================

    @Column(
        name = "booking_reference",
        nullable = false,
        length = 50
    )
    private String bookingReference;

    // ==========================================
    // CUSTOMER RELATIONSHIP
    // ==========================================

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private User customer;

    // ==========================================
    // ROOM TYPE RELATIONSHIP
    // ==========================================

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_type_id", nullable = false)
    private RoomType roomType;

    @OneToMany(mappedBy = "reservation", fetch = FetchType.LAZY)
    private List<ReservationGuest> reservationGuests = new ArrayList<>();

    // ==========================================
    // BOOKING DATES & GUEST COUNT
    // ==========================================

    @Column(name = "check_in_date", nullable = false)
    private LocalDate checkInDate;

    @Column(name = "check_out_date", nullable = false)
    private LocalDate checkOutDate;

    @Column(name = "guest_count", nullable = false)
    private Integer guestCount = 1;

    @Column(name = "adults", nullable = false)
    private Integer adults = 1;

    @Column(name = "children", nullable = false)
    private Integer children = 0;

    @Column(name = "room_quantity", nullable = false)
    private Integer roomQuantity = 1;

    // ==========================================
    // PRICE SNAPSHOTS
    // ==========================================

    @Column(
        name = "nightly_rate",
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal nightlyRate;

    @Column(name = "number_of_nights", nullable = false)
    private Integer numberOfNights;

    @Column(
        name = "subtotal",
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal subtotal;

    @ColumnDefault("0.00")
    @Column(
        name = "tax_rate",
        nullable = false,
        precision = 5,
        scale = 2
    )
    private BigDecimal taxRate = BigDecimal.ZERO;

    @Column(
        name = "tax_amount",
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal taxAmount = BigDecimal.ZERO;

    @Column(
        name = "additional_fees",
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal additionalFees = BigDecimal.ZERO;

    @Column(
        name = "discount_amount",
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal discountAmount = BigDecimal.ZERO;

    @Column(
        name = "total_amount",
        nullable = false,
        precision = 12,
        scale = 2
    )
    private BigDecimal totalAmount;

    @Column(name = "currency", nullable = false, length = 3)
    private String currency = "USD";

    // ==========================================
    // RESERVATION STATUS & SOURCE
    // ==========================================

    @Enumerated(EnumType.STRING)
    @Column(
        name = "status",
        nullable = false,
        length = 30
    )
    private ReservationStatus status = ReservationStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(
        name = "source",
        nullable = false,
        length = 30
    )
    private ReservationSource source = ReservationSource.WEBSITE;

    // ==========================================
    // ADDITIONAL INFORMATION
    // ==========================================

    @Column(name = "special_requests", columnDefinition = "TEXT")
    private String specialRequests;

    @Column(name = "room_preferences", columnDefinition = "TEXT")
    private String roomPreferences;

    @Column(name = "expected_arrival_at")
    private LocalDateTime expectedArrivalAt;

    @Column(name = "cancellation_reason", columnDefinition = "TEXT")
    private String cancellationReason;

    @Column(name = "pending_expires_at")
    private LocalDateTime pendingExpiresAt;

    @Column(name = "idempotency_key", length = 100)
    private String idempotencyKey;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    // ==========================================
    // USER AUDIT RELATIONSHIPS
    // ==========================================

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "canceled_by")
    private User canceledBy;
}
