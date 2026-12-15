package com.hotel.hotel_reservation_system.model;

import com.hotel.hotel_reservation_system.enums.RoomTypeCategory;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.BatchSize;
import org.hibernate.annotations.ColumnDefault;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Getter
@Setter
@NoArgsConstructor
@Entity
@Table(
    name = "room_types",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_room_types_name",
            columnNames = "name"
        )
    }
)
public class RoomType extends AuditableEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 100)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private RoomTypeCategory category;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Column(name = "base_price", nullable = false, precision = 12, scale = 2)
    private BigDecimal basePrice;

    @Column(name = "max_occupancy", nullable = false)
    private Integer maxOccupancy;

    @Column(name = "bed_type", length = 100)
    private String bedType;

    @Column(name = "room_size", precision = 8, scale = 2)
    private BigDecimal roomSize;

    @ColumnDefault("true")
    @Column(name = "is_active", nullable = false)
    private boolean active = true;

    @BatchSize(size = 50)
    @OneToMany(mappedBy = "roomType", cascade = CascadeType.ALL, orphanRemoval = true)
    private Set<RoomTypeFacility> roomTypeFacilities = new HashSet<>();

    @BatchSize(size = 50)
    @OneToMany(mappedBy = "roomType", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<RoomPhoto> photos = new ArrayList<>();

    @OneToMany(mappedBy = "roomType", fetch = FetchType.LAZY)
    private List<Room> rooms = new ArrayList<>();

    @Version
    @Column(name = "version", nullable = false)
    private Long version;
    @Transient
    public Set<Facility> getFacilities() {
        Set<Facility> facilities = new HashSet<>();
        for (RoomTypeFacility roomTypeFacility : roomTypeFacilities) {
            if (roomTypeFacility.getFacility() != null) {
                facilities.add(roomTypeFacility.getFacility());
            }
        }
        return facilities;
    }

    public void setFacilities(Set<Facility> facilities) {
        this.roomTypeFacilities.clear();
        if (facilities == null) {
            return;
        }
        for (Facility facility : facilities) {
            this.roomTypeFacilities.add(new RoomTypeFacility(this, facility));
        }
    }
}
