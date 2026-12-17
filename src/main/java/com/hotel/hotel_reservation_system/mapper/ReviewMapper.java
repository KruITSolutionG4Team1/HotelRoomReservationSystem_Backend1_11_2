package com.hotel.hotel_reservation_system.mapper;

import com.hotel.hotel_reservation_system.dto.response.review.PublicReviewResponse;
import com.hotel.hotel_reservation_system.dto.response.review.ReviewResponse;
import com.hotel.hotel_reservation_system.model.Review;
import org.springframework.stereotype.Component;

@Component
public class ReviewMapper {
    public ReviewResponse toResponse(Review review) {
        return ReviewResponse.builder()
                .id(review.getId())
                .reservationId(review.getReservation().getId())
                .bookingReference(review.getReservation().getBookingReference())
                .rating(review.getRating())
                .comment(review.getComment())
                .status(review.getStatus())
                .createdAt(review.getCreatedAt())
                .build();
    }

    public PublicReviewResponse toPublicResponse(Review review) {
        return PublicReviewResponse.builder()
                .id(review.getId())
                .customerName(review.getCustomer().getFullName())
                .roomTypeName(review.getReservation().getRoomType().getName())
                .rating(review.getRating())
                .comment(review.getComment())
                .createdAt(review.getCreatedAt())
                .build();
    }
}
