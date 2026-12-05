
package com.hotel.hotel_reservation_system.model;

import com.hotel.hotel_reservation_system.enums.ReviewStatus;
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
    name = "reviews",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_reviews_reservation_id",
            columnNames = "reservation_id"
        )
    },
    indexes = {
        @Index(
            name = "idx_reviews_status_created",
            columnList = "status, created_at"
        ),
        @Index(
            name = "idx_reviews_customer",
            columnList = "customer_id"
        )
    }
)
public class Review extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Reservation being reviewed
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
        name = "reservation_id",
        nullable = false,
        unique = true
    )
    private Reservation reservation;

    // Customer who submitted the review
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private User customer;

    // Rating from 1 to 5 stars
    @Column(nullable = false)
    private Integer rating;

    // Customer feedback
    @Column(columnDefinition = "TEXT")
    private String comment;

    // Review publication status
    @ColumnDefault("'PENDING'")
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private ReviewStatus status = ReviewStatus.PENDING;

    // User who reviewed or moderated the review
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reviewed_by")
    private User reviewedBy;

    // Date and time the review was reviewed
    @Column(name = "reviewed_at")
    private LocalDateTime reviewedAt;
}
