package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.review.CreateReviewRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.review.PublicReviewResponse;
import com.hotel.hotel_reservation_system.dto.response.review.ReviewResponse;
import org.springframework.data.domain.Pageable;

public interface ReviewService {

    ReviewResponse createMyReview(CreateReviewRequest request);

    PageResponse<ReviewResponse> getMyReviews(Pageable pageable);

    PageResponse<PublicReviewResponse> getPublicReviews(Pageable pageable);

    PageResponse<ReviewResponse> getPendingReviews(Pageable pageable);

    ReviewResponse publishReview(Long reviewId);

    ReviewResponse hideReview(Long reviewId);
}
