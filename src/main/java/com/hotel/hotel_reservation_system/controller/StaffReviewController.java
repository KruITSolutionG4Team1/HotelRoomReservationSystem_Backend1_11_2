package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.review.ReviewResponse;
import com.hotel.hotel_reservation_system.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/staff/reviews")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
@Tag(name = "Staff Reviews", description = "Admin review moderation endpoints")
public class StaffReviewController {

    private final ReviewService reviewService;

    @Operation(summary = "List reviews waiting for moderation")
    @GetMapping
    public ApiResponse<PageResponse<ReviewResponse>> getPendingReviews(@PageableDefault(size = 10) Pageable pageable) {
        return ApiResponse.success(reviewService.getPendingReviews(pageable));
    }

    @Operation(summary = "Publish a review")
    @PostMapping("/{reviewId}/publish")
    public ApiResponse<ReviewResponse> publish(@PathVariable Long reviewId) {
        return ApiResponse.success("Review published", reviewService.publishReview(reviewId));
    }

    @Operation(summary = "Hide a published review")
    @PostMapping("/{reviewId}/hide")
    public ApiResponse<ReviewResponse> hide(@PathVariable Long reviewId) {
        return ApiResponse.success("Review hidden", reviewService.hideReview(reviewId));
    }
}
