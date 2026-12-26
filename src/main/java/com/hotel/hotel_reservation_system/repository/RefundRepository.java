package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.enums.RefundStatus;
import com.hotel.hotel_reservation_system.model.Refund;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RefundRepository extends JpaRepository<Refund, Long>, JpaSpecificationExecutor<Refund> {

    Optional<Refund> findByRequestKey(String requestKey);

    Optional<Refund> findByRefundReference(String refundReference);

    boolean existsByRefundReference(String refundReference);

    List<Refund> findByPaymentIdOrderByCreatedAtDesc(Long paymentId);

    List<Refund> findByReservationIdOrderByCreatedAtDesc(Long reservationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Refund r where r.id = :id")
    Optional<Refund> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"payment", "reservation", "reservation.customer"})
    Page<Refund> findByReservationIdOrderByCreatedAtDesc(Long reservationId, Pageable pageable);

    @EntityGraph(attributePaths = {"payment", "reservation", "reservation.customer"})
    Page<Refund> findByReservationCustomerIdOrderByCreatedAtDesc(Long customerId, Pageable pageable);

    @Query("""
            select coalesce(sum(r.amount), 0)
            from Refund r
            where r.payment.id = :paymentId
              and r.refundStatus in :statuses
            """)
    BigDecimal sumByPaymentIdAndStatus(
            @Param("paymentId") Long paymentId,
            @Param("statuses") Collection<RefundStatus> statuses
    );

    @Query("""
            select coalesce(sum(r.amount), 0)
            from Refund r
            where r.reservation.id = :reservationId
              and r.refundStatus in :statuses
            """)
    BigDecimal sumByReservationIdAndStatus(
            @Param("reservationId") Long reservationId,
            @Param("statuses") Collection<RefundStatus> statuses
    );
}
