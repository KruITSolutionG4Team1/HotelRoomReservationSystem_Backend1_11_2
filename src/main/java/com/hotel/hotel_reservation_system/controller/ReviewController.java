package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.review.CreateReviewRequest;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.review.PublicReviewResponse;
import com.hotel.hotel_reservation_system.dto.response.review.ReviewResponse;
import com.hotel.hotel_reservation_system.service.ReviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/reviews")
@RequiredArgsConstructor
@Tag(name = "Reviews", description = "Customer review and public review endpoints")
public class ReviewController {

    private final ReviewService reviewService;

    @Operation(summary = "Submit a review for a completed stay")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('CUSTOMER')")
    public ApiResponse<ReviewResponse> createMyReview(@Valid @RequestBody CreateReviewRequest request) {
        return ApiResponse.success("Review submitted", reviewService.createMyReview(request));
    }

    @Operation(summary = "List my reviews")
    @GetMapping("/mine")
    @PreAuthorize("hasRole('CUSTOMER')")
    public ApiResponse<PageResponse<ReviewResponse>> getMyReviews(@PageableDefault(size = 10) Pageable pageable) {
        return ApiResponse.success(reviewService.getMyReviews(pageable));
    }

    @Operation(summary = "List published public reviews")
    @GetMapping("/public")
    @PreAuthorize("permitAll()")
    public ApiResponse<PageResponse<PublicReviewResponse>> getPublicReviews(@PageableDefault(size = 10) Pageable pageable) {
        return ApiResponse.success(reviewService.getPublicReviews(pageable));
    }
}
