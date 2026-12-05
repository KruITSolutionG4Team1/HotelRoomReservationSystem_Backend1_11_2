package com.hotel.hotel_reservation_system.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "room_type_facilities")
public class RoomTypeFacility {

    @EmbeddedId
    private RoomTypeFacilityId id = new RoomTypeFacilityId();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("roomTypeId")
    @JoinColumn(name = "room_type_id", nullable = false)
    private RoomType roomType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("facilityId")
    @JoinColumn(name = "facility_id", nullable = false)
    private Facility facility;

    public RoomTypeFacility(RoomType roomType, Facility facility) {
        this.roomType = roomType;
        this.facility = facility;
        this.id = new RoomTypeFacilityId(roomType.getId(), facility.getId());
    }
    public RoomTypeFacilityId getId() { return id; }
    public void setId(RoomTypeFacilityId id) { this.id = id; }
    public RoomType getRoomType() { return roomType; }
    public void setRoomType(RoomType roomType) { this.roomType = roomType; }
    public Facility getFacility() { return facility; }
    public void setFacility(Facility facility) { this.facility = facility; }

}
