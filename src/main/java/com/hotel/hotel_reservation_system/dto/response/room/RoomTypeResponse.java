package com.hotel.hotel_reservation_system.dto.response.room;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import com.hotel.hotel_reservation_system.enums.RoomTypeCategory;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoomTypeResponse {

    private Long id;

    private String name;

    private RoomTypeCategory category;

    private String description;

    private BigDecimal basePrice;

    private Integer maxOccupancy;

    private String bedType;

    private BigDecimal roomSize;

    private boolean active;

    @Builder.Default
    private List<RoomFacilityResponse> facilities = List.of();

    @Builder.Default
    private List<RoomTypeImageResponse> images = List.of();

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
