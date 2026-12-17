package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.enums.ReviewStatus;
import com.hotel.hotel_reservation_system.model.Review;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ReviewRepository extends JpaRepository<Review, Long> {
    boolean existsByReservationId(Long reservationId);
    Optional<Review> findByIdAndCustomerId(Long id,Long customerId);
    Optional<Review> findByReservationIdAndCustomerId(Long reservationId,Long customerId);
    @EntityGraph(attributePaths = {"reservation","reservation.roomType"})
    Page<Review> findByCustomerIdOrderByCreatedAtDesc(Long customerId,Pageable pageable);
    @EntityGraph(attributePaths = {"customer","reservation","reservation.roomType"})
    Page<Review> findByStatusOrderByCreatedAtDesc(ReviewStatus status,Pageable pageable);
}
