package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.model.Payment;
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
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long>, JpaSpecificationExecutor<Payment> {

    List<Payment> findByReservationIdOrderByCreatedAtDesc(Long reservationId);

    List<Payment> findByReservationIdAndPaymentStatusInOrderByCreatedAtDesc(Long reservationId, Collection<PaymentStatus> statuses);

    Optional<Payment> findTopByReservationIdAndPaymentStatusOrderByCreatedAtDesc(Long reservationId, PaymentStatus paymentStatus);

    Optional<Payment> findByIdempotencyKey(String idempotencyKey);

    List<Payment> findByPaymentStatusAndNlbankCheckoutUrlNotNullAndCreatedAtAfter(
            PaymentStatus paymentStatus, LocalDateTime createdAtAfter);

    Optional<Payment> findByReceiptNumber(String receiptNumber);

    boolean existsByReceiptNumber(String receiptNumber);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.id = :id")
    Optional<Payment> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"reservation", "reservation.customer"})
    Page<Payment> findByReservationIdOrderByCreatedAtDesc(Long reservationId, Pageable pageable);

    @EntityGraph(attributePaths = {"reservation", "reservation.customer"})
    Page<Payment> findByReservationCustomerIdOrderByCreatedAtDesc(Long customerId, Pageable pageable);

    @Query("""
            select coalesce(sum(p.amount), 0)
            from Payment p
            where p.reservation.id = :reservationId
              and p.paymentStatus in :statuses
            """)
    BigDecimal sumByReservationIdAndStatus(
            @Param("reservationId") Long reservationId,
            @Param("statuses") Collection<PaymentStatus> statuses
    );

    @Query("""
            select coalesce(sum(p.amount), 0)
            from Payment p
            where p.reservation.id = :reservationId
            """)
    BigDecimal sumByReservationId(@Param("reservationId") Long reservationId);
}
