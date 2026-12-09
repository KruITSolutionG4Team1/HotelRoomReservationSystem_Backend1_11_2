package com.hotel.hotel_reservation_system.dto.response.room;

import java.time.LocalDateTime;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoomTypeImageResponse {
    private Long id;
    private String imageUrl;
    private String caption;
    private Integer displayOrder;
    private boolean primary;
    private LocalDateTime createdAt;
}
