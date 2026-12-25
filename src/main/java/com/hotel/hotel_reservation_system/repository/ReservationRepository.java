package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.model.Reservation;
import jakarta.persistence.LockModeType;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long>, JpaSpecificationExecutor<Reservation> {

    long countByStatus(com.hotel.hotel_reservation_system.enums.ReservationStatus status);

    long countByCheckInDateAndStatusIn(java.time.LocalDate checkInDate,
                                       java.util.Collection<com.hotel.hotel_reservation_system.enums.ReservationStatus> statuses);

    long countByCheckOutDateAndStatusIn(java.time.LocalDate checkOutDate,
                                        java.util.Collection<com.hotel.hotel_reservation_system.enums.ReservationStatus> statuses);


    boolean existsByBookingReference(String bookingReference);

    Optional<Reservation> findByBookingReference(String bookingReference);

    Optional<Reservation> findByBookingReferenceAndCustomerId(
            String bookingReference,
            Long customerId
    );

    Optional<Reservation> findByCustomerIdAndIdempotencyKey(
            Long customerId,
            String idempotencyKey
    );

    List<Reservation> findByCustomerIdOrderByCreatedAtDesc(Long customerId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reservation r where r.id = :id")
    Optional<Reservation> findByIdForUpdate(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reservation r where r.bookingReference = :bookingReference")
    Optional<Reservation> findByBookingReferenceForUpdate(
            @Param("bookingReference") String bookingReference
    );

    @Query("""
            select r.id
            from Reservation r
            where r.status = :status
              and r.pendingExpiresAt <= :now
            order by r.pendingExpiresAt asc
            """)
    List<Long> findExpirableReservationIds(
            @Param("status") ReservationStatus status,
            @Param("now") LocalDateTime now,
            Pageable pageable
    );

    @Query("""
            select coalesce(sum(r.roomQuantity), 0L)
            from Reservation r
            where r.roomType.id = :roomTypeId
              and r.status in :blockingStatuses
              and (
                    r.status <> com.hotel.hotel_reservation_system.enums.ReservationStatus.PENDING
                    or r.pendingExpiresAt > :now
              )
              and r.checkInDate < :checkOutDate
              and r.checkOutDate > :checkInDate
            """)
    Long sumBlockingRoomQuantity(
            @Param("roomTypeId") Long roomTypeId,
            @Param("blockingStatuses") Collection<ReservationStatus> blockingStatuses,
            @Param("checkInDate") LocalDate checkInDate,
            @Param("checkOutDate") LocalDate checkOutDate,
            @Param("now") LocalDateTime now
    );
    @EntityGraph(attributePaths = {"roomType"})
    Page<Reservation> findByCustomerIdOrderByCreatedAtDesc(Long customerId, Pageable pageable);

    @EntityGraph(attributePaths = {"roomType"})
    Page<Reservation> findByCustomerIdAndStatusOrderByCreatedAtDesc(Long customerId, ReservationStatus status, Pageable pageable);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Reservation r where r.bookingReference = :bookingReference and r.customer.id = :customerId")
    Optional<Reservation> findByBookingReferenceAndCustomerIdForUpdate(@Param("bookingReference") String bookingReference, @Param("customerId") Long customerId);

    @EntityGraph(attributePaths = {"roomType", "customer"})
    Page<Reservation> findByStatusAndCheckInDateOrderByCreatedAtAsc(ReservationStatus status, LocalDate checkInDate, Pageable pageable);

    @EntityGraph(attributePaths = {"roomType", "customer"})
    Page<Reservation> findByStatusAndCheckOutDateOrderByCreatedAtAsc(ReservationStatus status, LocalDate checkOutDate, Pageable pageable);

    @EntityGraph(attributePaths = {"roomType", "customer"})
    Page<Reservation> findByStatusOrderByUpdatedAtDesc(ReservationStatus status, Pageable pageable);
    @Query("""
        select coalesce(sum(r.roomQuantity), 0L)
        from Reservation r
        where r.roomType.id = :roomTypeId
          and r.id <> :excludeReservationId
          and r.status in :blockingStatuses
          and (
                r.status <> com.hotel.hotel_reservation_system.enums.ReservationStatus.PENDING
                or r.pendingExpiresAt > :now
          )
          and r.checkInDate < :checkOutDate
          and r.checkOutDate > :checkInDate
        """)
Long sumBlockingRoomQuantityExcludingReservation(
        @Param("roomTypeId") Long roomTypeId,
        @Param("excludeReservationId") Long excludeReservationId,
        @Param("blockingStatuses") Collection<ReservationStatus> blockingStatuses,
        @Param("checkInDate") LocalDate checkInDate,
        @Param("checkOutDate") LocalDate checkOutDate,
        @Param("now") LocalDateTime now
);
@Override
@EntityGraph(attributePaths = {"roomType","customer"})
Page<Reservation> findAll(Specification<Reservation> spec, Pageable pageable);

}
