package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.request.review.CreateReviewRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.review.PublicReviewResponse;
import com.hotel.hotel_reservation_system.dto.response.review.ReviewResponse;
import com.hotel.hotel_reservation_system.enums.NotificationType;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.ReviewStatus;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.mapper.ReviewMapper;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.Review;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.ReviewRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CurrentUserProvider;
import com.hotel.hotel_reservation_system.service.NotificationService;
import com.hotel.hotel_reservation_system.service.ReviewService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReviewServiceImpl implements ReviewService {

    private static final Set<ReservationStatus> REVIEW_ELIGIBLE_STATUSES =
            Set.of(ReservationStatus.COMPLETED, ReservationStatus.CHECKED_OUT);

    private final ReviewRepository reviewRepository;
    private final ReservationRepository reservationRepository;
    private final UserRepository userRepository;
    private final CurrentUserProvider currentUserProvider;
    private final NotificationService notificationService;
    private final ReviewMapper reviewMapper;

    @Override
    @Transactional
    public ReviewResponse createMyReview(CreateReviewRequest request) {
        User customer = getCurrentUser();
        Reservation reservation = resolveReservation(request, customer);

        if (!REVIEW_ELIGIBLE_STATUSES.contains(reservation.getStatus())) {
            throw new ConflictException("Review is only allowed for completed stays");
        }
        if (reviewRepository.existsByReservationId(reservation.getId())) {
            throw new ConflictException("Review already exists for this reservation");
        }
        if (request.getRating() == null || request.getRating() < 1 || request.getRating() > 5) {
            throw new BadRequestException("Rating must be between 1 and 5");
        }

        Review review = new Review();
        review.setReservation(reservation);
        review.setCustomer(customer);
        review.setRating(request.getRating());
        review.setComment(request.getComment() == null ? null : request.getComment().trim());
        review.setStatus(ReviewStatus.PENDING);
        Review saved = reviewRepository.save(review);
        notificationService.notifyUser(
                customer.getId(),
                NotificationType.SYSTEM,
                "Review submitted",
                "Your review for reservation " + reservation.getBookingReference() + " was submitted.",
                "REVIEW",
                saved.getId()
        );
        return reviewMapper.toResponse(saved);
    }

    @Override
    public PageResponse<ReviewResponse> getMyReviews(Pageable pageable) {
        return PageResponse.from(
                reviewRepository.findByCustomerIdOrderByCreatedAtDesc(currentUserId(), pageable),
                reviewMapper::toResponse
        );
    }

    @Override
    public PageResponse<PublicReviewResponse> getPublicReviews(Pageable pageable) {
        return PageResponse.from(
                reviewRepository.findByStatusOrderByCreatedAtDesc(ReviewStatus.PUBLISHED, pageable),
                reviewMapper::toPublicResponse
        );
    }

    @Override
    public PageResponse<ReviewResponse> getPendingReviews(Pageable pageable) {
        return PageResponse.from(
                reviewRepository.findByStatusOrderByCreatedAtDesc(ReviewStatus.PENDING, pageable),
                reviewMapper::toResponse
        );
    }

    @Override
    @Transactional
    public ReviewResponse publishReview(Long reviewId) {
        return moderateReview(
                reviewId,
                ReviewStatus.PUBLISHED,
                "Review published",
                "Your review has been published."
        );
    }

    @Override
    @Transactional
    public ReviewResponse hideReview(Long reviewId) {
        return moderateReview(
                reviewId,
                ReviewStatus.HIDDEN,
                "Review hidden",
                "Your review is no longer publicly visible."
        );
    }

    private ReviewResponse moderateReview(
            Long reviewId,
            ReviewStatus targetStatus,
            String notificationTitle,
            String notificationMessage
    ) {
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found"));
        if (review.getStatus() == targetStatus) {
            throw new ConflictException("Review is already " + targetStatus.name().toLowerCase(Locale.ROOT));
        }

        User moderator = getCurrentUser();
        review.setStatus(targetStatus);
        review.setReviewedBy(moderator);
        review.setReviewedAt(LocalDateTime.now(ZoneOffset.UTC));
        Review saved = reviewRepository.save(review);
        notificationService.notifyUser(
                review.getCustomer().getId(),
                NotificationType.SYSTEM,
                notificationTitle,
                notificationMessage,
                "REVIEW",
                saved.getId()
        );
        return reviewMapper.toResponse(saved);
    }

    private Reservation resolveReservation(CreateReviewRequest request, User customer) {
        String bookingReference = request.getBookingReference() == null ? "" : request.getBookingReference().trim();
        if (!bookingReference.isEmpty()) {
            return reservationRepository.findByBookingReferenceAndCustomerId(bookingReference, customer.getId())
                    .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
        }
        if (request.getReservationId() != null) {
            return reservationRepository.findById(request.getReservationId())
                    .filter(r -> r.getCustomer().getId().equals(customer.getId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
        }
        throw new BadRequestException("bookingReference is required");
    }

    private Long currentUserId() {
        return currentUserProvider.requirePrincipal().getId();
    }

    private User getCurrentUser() {
        return userRepository.findById(currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
