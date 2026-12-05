
package com.hotel.hotel_reservation_system.model;

import com.hotel.hotel_reservation_system.enums.CleaningTaskStatus;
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
@Table(name = "cleaning_tasks")
public class CleaningTask extends AuditableEntity {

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
    // ASSIGNED HOUSEKEEPING STAFF
    // ==========================================

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assigned_to")
    private User assignedTo;

    // ==========================================
    // TASK INFORMATION
    // ==========================================

    @Column(name = "task_description", columnDefinition = "TEXT")
    private String taskDescription;

    // ==========================================
    // CLEANING STATUS
    // ==========================================

    @ColumnDefault("'PENDING'")
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private CleaningTaskStatus status = CleaningTaskStatus.PENDING;

    // ==========================================
    // STAFF AUDIT RELATIONSHIPS
    // ==========================================

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    private User createdBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "started_by")
    private User startedBy;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "completed_by")
    private User completedBy;

    // ==========================================
    // TASK TIMESTAMPS
    // ==========================================

    @Column(name = "assigned_at")
    private LocalDateTime assignedAt;

    @Column(name = "started_at")
    private LocalDateTime startedAt;

    @Column(name = "completed_at")
    private LocalDateTime completedAt;
}
