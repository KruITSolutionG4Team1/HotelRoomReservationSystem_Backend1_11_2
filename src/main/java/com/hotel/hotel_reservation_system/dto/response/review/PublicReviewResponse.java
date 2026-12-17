package com.hotel.hotel_reservation_system.dto.response.review;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublicReviewResponse {
    private Long id;
    private String customerName;
    private String roomTypeName;
    private Integer rating;
    private String comment;
    private LocalDateTime createdAt;
}
