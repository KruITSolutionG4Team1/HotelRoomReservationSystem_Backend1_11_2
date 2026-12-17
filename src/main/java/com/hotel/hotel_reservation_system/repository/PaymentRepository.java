package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.model.Payment;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface PaymentRepository extends JpaRepository<Payment, Long> {
    List<Payment> findByReservationIdOrderByCreatedAtDesc(Long reservationId);
    List<Payment> findByReservationIdAndPaymentStatusInOrderByCreatedAtDesc(Long reservationId, Collection<PaymentStatus> statuses);
    Optional<Payment> findTopByReservationIdAndPaymentStatusOrderByCreatedAtDesc(Long reservationId, PaymentStatus paymentStatus);
}
