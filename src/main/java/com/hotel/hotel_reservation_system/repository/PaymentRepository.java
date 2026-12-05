package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.Payment;
import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
}
