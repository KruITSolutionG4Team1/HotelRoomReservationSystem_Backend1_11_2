package com.hotel.hotel_reservation_system.dto.request.review;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class CreateReviewRequest {

    /**
     * Preferred identifier: the customer-facing booking reference (e.g. {@code RS-20261229-ABC123}).
     * Falls back to {@link #reservationId} when absent (legacy clients).
     */
    private String bookingReference;

    /** Internal reservation PK — legacy clients only; prefer {@link #bookingReference}. */
    private Long reservationId;

    @NotNull(message = "Rating is required")
    @Min(value = 1, message = "Rating must be at least 1")
    @Max(value = 5, message = "Rating must be at most 5")
    private Integer rating;

    @Size(max = 2000, message = "Comment must not exceed 2000 characters")
    private String comment;
}
