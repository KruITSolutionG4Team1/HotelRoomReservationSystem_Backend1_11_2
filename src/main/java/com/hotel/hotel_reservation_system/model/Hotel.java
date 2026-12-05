package com.hotel.hotel_reservation_system.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;

import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
    name = "hotel_profile",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_hotel_profile_singleton_key",
            columnNames = "singleton_key"
        )
    }
)
public class Hotel extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ColumnDefault("1")
    @Column(name = "singleton_key", nullable = false)
    private Integer singletonKey = 1;

    @Column(name = "hotel_name", nullable = false, length = 200)
    private String hotelName;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "address", length = 500)
    private String address;

    @Column(length = 100)
    private String city;

    @Column(length = 100)
    private String country;

    @Column(length = 30)
    private String phone;

    @Column(length = 150)
    private String email;

    @Column(name = "website", length = 255)
    private String website;

    @Column(name = "check_in_time")
    private LocalTime checkInTime;

    @Column(name = "check_out_time")
    private LocalTime checkOutTime;

    @ColumnDefault("12.00")
    @Column(name = "tax_rate", nullable = false, precision = 5, scale = 2)
    private BigDecimal taxRate = new BigDecimal("12.00");

    @Column(name = "cancellation_policy", columnDefinition = "TEXT")
    private String cancellationPolicy;

    @Column(name = "payment_policy", columnDefinition = "TEXT")
    private String paymentPolicy;

    @Column(name = "other_policies", columnDefinition = "TEXT")
    private String otherPolicies;

    @Column(name = "logo_url", length = 500)
    private String logoUrl;

    @OneToMany(mappedBy = "hotel", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<HotelPhoto> images = new ArrayList<>();

    @OneToMany(mappedBy = "hotel", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<HotelFacility> hotelFacilities = new HashSet<>();

    @Transient
    public Set<Facility> getFacilities() {
        Set<Facility> facilities = new HashSet<>();
        for (HotelFacility hotelFacility : hotelFacilities) {
            if (hotelFacility.getFacility() != null) {
                facilities.add(hotelFacility.getFacility());
            }
        }
        return facilities;
    }

    public void setFacilities(Set<Facility> facilities) {
        this.hotelFacilities.clear();
        if (facilities == null) {
            return;
        }
        for (Facility facility : facilities) {
            this.hotelFacilities.add(new HotelFacility(this, facility));
        }
    }
}
