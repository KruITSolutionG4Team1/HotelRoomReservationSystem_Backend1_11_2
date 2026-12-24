
package com.hotel.hotel_reservation_system.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
    name = "stays",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_stays_reservation_id",
            columnNames = "reservation_id"
        )
    }
)
public class Stay extends AuditableEntity {

    // ==========================================
    // PRIMARY KEY
    // ==========================================

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ==========================================
    // RESERVATION RELATIONSHIP
    // One reservation can have only one stay
    // ==========================================

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "reservation_id", nullable = false)
    private Reservation reservation;

    // ==========================================
    // PHYSICAL ROOM ASSIGNMENT
    // ==========================================

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    // ==========================================
    // CHECK-IN / CHECK-OUT INFORMATION
    // ==========================================

    @Column(name = "actual_check_in")
    private LocalDateTime actualCheckIn;

    @Column(name = "actual_check_out")
    private LocalDateTime actualCheckOut;

    // ==========================================
    // STAFF RESPONSIBLE
    // ==========================================

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "checked_in_by")
    private User checkedInBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "checked_out_by")
    private User checkedOutBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_by")
    private User assignedBy;

    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;

    // ==========================================
    // ADDITIONAL INFORMATION
    // ==========================================

    @Column(columnDefinition = "TEXT")
    private String notes;
}
