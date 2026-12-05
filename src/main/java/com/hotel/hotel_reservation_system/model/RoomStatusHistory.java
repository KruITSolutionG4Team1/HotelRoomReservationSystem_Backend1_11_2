
package com.hotel.hotel_reservation_system.model;

import com.hotel.hotel_reservation_system.enums.RoomStatus;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "room_status_history")
public class RoomStatusHistory {

    // ==========================================
    // PRIMARY KEY
    // ==========================================

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // ==========================================
    // ROOM RELATIONSHIP
    // ==========================================

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    // ==========================================
    // STATUS CHANGE INFORMATION
    // ==========================================

    @Enumerated(EnumType.STRING)
    @Column(name = "previous_status", length = 30)
    private RoomStatus previousStatus;

    @Enumerated(EnumType.STRING)
    @Column(name = "new_status", nullable = false, length = 30)
    private RoomStatus newStatus;

    // ==========================================
    // STAFF RELATIONSHIP
    // ==========================================

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "changed_by")
    private User changedBy;

    // ==========================================
    // CHANGE REASON
    // ==========================================

    @Column(columnDefinition = "TEXT")
    private String reason;

    // ==========================================
    // CREATED TIMESTAMP
    // ==========================================

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        this.createdAt = LocalDateTime.now(ZoneOffset.UTC);
    }
}
