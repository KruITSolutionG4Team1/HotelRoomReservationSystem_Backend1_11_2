package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.enums.EmailStatus;
import com.hotel.hotel_reservation_system.model.EmailOutBox;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface EmailOutBoxRepository extends JpaRepository<EmailOutBox, Long> {
    List<EmailOutBox> findByStatusInAndScheduledAtLessThanEqualOrderByCreatedAtAsc(List<EmailStatus> statuses, LocalDateTime now, Pageable pageable);
}
