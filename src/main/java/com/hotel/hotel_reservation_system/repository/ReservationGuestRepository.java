package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.ReservationGuest;
import com.hotel.hotel_reservation_system.model.ReservationGuestId;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

import java.util.Collection;
import java.util.List;

public interface ReservationGuestRepository extends JpaRepository<ReservationGuest, ReservationGuestId> {

    @Query("select rg from ReservationGuest rg where rg.reservation.id = :reservationId and rg.isPrimary = true")
    Optional<ReservationGuest> findPrimaryByReservationId(@Param("reservationId") Long reservationId);

    @Query("select rg from ReservationGuest rg join fetch rg.guest where rg.reservation.id in :reservationIds and rg.isPrimary = true")
    List<ReservationGuest> findPrimaryByReservationIds(@Param("reservationIds") Collection<Long> reservationIds);
}
