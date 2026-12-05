package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.ServiceRequest;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ServiceRequestRepository extends JpaRepository<ServiceRequest, Long> {
}
