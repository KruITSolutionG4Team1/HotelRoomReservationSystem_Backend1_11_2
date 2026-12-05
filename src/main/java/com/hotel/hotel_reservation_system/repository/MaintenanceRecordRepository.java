package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.MaintenanceRecord;
import org.springframework.data.jpa.repository.JpaRepository;

public interface MaintenanceRecordRepository extends JpaRepository<MaintenanceRecord, Long> {
}
