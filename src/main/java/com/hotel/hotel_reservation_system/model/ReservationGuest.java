package com.hotel.hotel_reservation_system.model;

import jakarta.persistence.*;
import org.hibernate.annotations.ColumnDefault;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "reservation_guests")
@Getter
@Setter
@NoArgsConstructor
public class ReservationGuest {

    @EmbeddedId
    private ReservationGuestId id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("reservationId")
    @JoinColumn(name = "reservation_id", nullable = false)
    private Reservation reservation;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("guestId")
    @JoinColumn(name = "guest_id", nullable = false)
    private Guest guest;

    @Column(name = "is_primary", nullable = false)
    private Boolean isPrimary = false;
}