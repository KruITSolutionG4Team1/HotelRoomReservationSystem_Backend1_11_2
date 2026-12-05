package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.CleaningTask;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CleaningTaskRepository extends JpaRepository<CleaningTask, Long> {
}
