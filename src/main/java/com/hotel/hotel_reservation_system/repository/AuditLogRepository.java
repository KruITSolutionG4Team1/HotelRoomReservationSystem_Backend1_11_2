package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.AuditLog;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
}
