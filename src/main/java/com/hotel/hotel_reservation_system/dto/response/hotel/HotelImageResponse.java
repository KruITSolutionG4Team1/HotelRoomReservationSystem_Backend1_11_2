package com.hotel.hotel_reservation_system.dto.response.hotel;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HotelImageResponse {
    private Long id;
    private String imageUrl;
    private String caption;
    private Integer displayOrder;
    private boolean primary;
    private LocalDateTime createdAt;
}
