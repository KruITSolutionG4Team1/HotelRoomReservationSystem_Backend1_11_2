package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.enums.ServiceRequestStatus;
import com.hotel.hotel_reservation_system.model.ServiceRequest;

import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ServiceRequestRepository extends JpaRepository<ServiceRequest, Long> {

    long countByStatusIn(java.util.Collection<ServiceRequestStatus> statuses);
    @EntityGraph(attributePaths = {"reservation"})
    Optional<ServiceRequest> findByIdAndCustomerId(Long id, Long customerId);

    @EntityGraph(attributePaths = {"reservation"})
    Page<ServiceRequest> findByCustomerIdOrderByCreatedAtDesc(Long customerId, Pageable pageable);

    @EntityGraph(attributePaths = {"reservation"})
    Page<ServiceRequest> findByCustomerIdAndStatusOrderByCreatedAtDesc(Long customerId, ServiceRequestStatus status, Pageable pageable);

    @EntityGraph(attributePaths = {"reservation", "assignedTo", "customer"})
    @Query("""
            select sr
            from ServiceRequest sr
            where (:status is null or sr.status = :status)
              and (:category is null or sr.category = :category)
              and (:assignedToUserId is null or sr.assignedTo.id = :assignedToUserId)
              and (:reservationId is null or sr.reservation.id = :reservationId)
            order by sr.createdAt desc
            """)
    Page<ServiceRequest> searchForStaff(@Param("status") ServiceRequestStatus status,
                                        @Param("category") String category,
                                        @Param("assignedToUserId") Long assignedToUserId,
                                        @Param("reservationId") Long reservationId,
                                        Pageable pageable);

    @EntityGraph(attributePaths = {"reservation", "assignedTo", "customer"})
    Optional<ServiceRequest> findWithDetailsById(Long id);
}
