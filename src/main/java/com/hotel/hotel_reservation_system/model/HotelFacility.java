package com.hotel.hotel_reservation_system.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(name = "hotel_facilities")
public class HotelFacility {

    @EmbeddedId
    private HotelFacilityId id = new HotelFacilityId();

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("hotelId")
    @JoinColumn(name = "hotel_id", nullable = false)
    private Hotel hotel;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @MapsId("facilityId")
    @JoinColumn(name = "facility_id", nullable = false)
    private Facility facility;

    public HotelFacility(Hotel hotel, Facility facility) {
        this.hotel = hotel;
        this.facility = facility;
        this.id = new HotelFacilityId(hotel.getId(), facility.getId());
    }
    public HotelFacilityId getId() { return id; }
    public void setId(HotelFacilityId id) { this.id = id; }
    public Hotel getHotel() { return hotel; }
    public void setHotel(Hotel hotel) { this.hotel = hotel; }
    public Facility getFacility() { return facility; }
    public void setFacility(Facility facility) { this.facility = facility; }

}
