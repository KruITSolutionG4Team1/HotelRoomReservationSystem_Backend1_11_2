package com.hotel.hotel_reservation_system.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;
import java.util.Objects;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
public class ReservationGuestId implements Serializable {

    @Column(name = "reservation_id")
    private Long reservationId;

    @Column(name = "guest_id")
    private Long guestId;

    public ReservationGuestId(Long reservationId, Long guestId) {
        this.reservationId = reservationId;
        this.guestId = guestId;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof ReservationGuestId that)) return false;

        return Objects.equals(reservationId, that.reservationId)
                && Objects.equals(guestId, that.guestId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(reservationId, guestId);
    }
}