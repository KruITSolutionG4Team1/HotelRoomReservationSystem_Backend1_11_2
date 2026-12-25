package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.Stay;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface StayRepository extends JpaRepository<Stay, Long> {

    long countByActualCheckOutIsNull();


    Optional<Stay> findByReservationId(Long reservationId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from Stay s where s.reservation.id = :reservationId")
    Optional<Stay> findByReservationIdForUpdate(@Param("reservationId") Long reservationId);

    boolean existsByRoomIdAndActualCheckOutIsNull(Long roomId);

    @Query("""
            select count(s) > 0 from Stay s
            where s.room.id = :roomId
              and s.actualCheckIn is not null
              and s.actualCheckOut is null
            """)
    boolean existsInHouseGuest(@Param("roomId") Long roomId);

    @Query("""
            select count(s) > 0 from Stay s
            where s.room.id = :roomId
              and s.actualCheckOut is null
              and s.reservation.id <> :excludeReservationId
              and s.reservation.checkInDate < :checkOutDate
              and s.reservation.checkOutDate > :checkInDate
            """)
    boolean existsOverlappingActiveStay(@Param("roomId") Long roomId,
                                        @Param("excludeReservationId") Long excludeReservationId,
                                        @Param("checkInDate") java.time.LocalDate checkInDate,
                                        @Param("checkOutDate") java.time.LocalDate checkOutDate);

    @Query("select s from Stay s join fetch s.room where s.reservation.id in :reservationIds and s.actualCheckOut is null")
    List<Stay> findActiveByReservationIds(@Param("reservationIds") Collection<Long> reservationIds);
}
