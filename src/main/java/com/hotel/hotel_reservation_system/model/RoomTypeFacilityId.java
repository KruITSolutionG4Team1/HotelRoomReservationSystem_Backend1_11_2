package com.hotel.hotel_reservation_system.model;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.EqualsAndHashCode;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.io.Serializable;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode
@Embeddable
public class RoomTypeFacilityId implements Serializable {

    @Column(name = "room_type_id")
    private Long roomTypeId;

    @Column(name = "facility_id")
    private Long facilityId;
}
