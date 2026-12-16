package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.model.Reservation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Optional;

public interface ReservationRepository extends JpaRepository<Reservation, Long> {

    boolean existsByBookingReference(String bookingReference);

    Optional<Reservation> findByBookingReference(String bookingReference);

    Optional<Reservation> findByCustomerIdAndIdempotencyKey(
            Long customerId,
            String idempotencyKey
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
}
