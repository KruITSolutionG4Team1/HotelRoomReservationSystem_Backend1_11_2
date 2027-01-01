package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.review.CreateReviewRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.review.PublicReviewResponse;
import com.hotel.hotel_reservation_system.dto.response.review.ReviewResponse;
import com.hotel.hotel_reservation_system.enums.NotificationType;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.ReviewStatus;
import com.hotel.hotel_reservation_system.enums.UserRole;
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
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.service.impl.ReviewServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReviewServiceImplTest {

    @Mock
    private ReviewRepository reviewRepository;
    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CurrentUserProvider currentUserProvider;
    @Mock
    private NotificationService notificationService;
    @Mock
    private ReviewMapper reviewMapper;

    @InjectMocks
    private ReviewServiceImpl reviewService;

    @Test
    void createMyReviewRejectsIncompleteStay() {
        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(customer()));
        when(userRepository.findById(7L)).thenReturn(Optional.of(customer()));
        when(reservationRepository.findById(100L))
                .thenReturn(Optional.of(reservation(ReservationStatus.CONFIRMED)));

        assertThrows(ConflictException.class, () -> reviewService.createMyReview(reviewRequest()));
    }

    @Test
    void createMyReviewRejectsAnotherCustomersStay() {
        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(customer()));
        when(userRepository.findById(7L)).thenReturn(Optional.of(customer()));
        when(reservationRepository.findById(100L))
                .thenReturn(Optional.of(reservation(ReservationStatus.COMPLETED, 99L)));

        assertThrows(ResourceNotFoundException.class, () -> reviewService.createMyReview(reviewRequest()));
    }

    @Test
    void createMyReviewRejectsDuplicateReview() {
        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(customer()));
        when(userRepository.findById(7L)).thenReturn(Optional.of(customer()));
        when(reservationRepository.findById(100L))
                .thenReturn(Optional.of(reservation(ReservationStatus.COMPLETED)));
        when(reviewRepository.existsByReservationId(100L)).thenReturn(true);

        assertThrows(ConflictException.class, () -> reviewService.createMyReview(reviewRequest()));
    }

    @Test
    void createMyReviewPersistsPendingReviewForEligibleStay() {
        ReviewResponse expected = ReviewResponse.builder().id(1L).rating(5).build();

        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(customer()));
        when(userRepository.findById(7L)).thenReturn(Optional.of(customer()));
        when(reservationRepository.findById(100L))
                .thenReturn(Optional.of(reservation(ReservationStatus.COMPLETED)));
        when(reviewRepository.existsByReservationId(100L)).thenReturn(false);
        when(reviewRepository.save(any(Review.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(reviewMapper.toResponse(any(Review.class))).thenReturn(expected);

        assertSame(expected, reviewService.createMyReview(reviewRequest()));

        ArgumentCaptor<Review> captor = ArgumentCaptor.forClass(Review.class);
        verify(reviewRepository).save(captor.capture());
        assertEquals(ReviewStatus.PENDING, captor.getValue().getStatus());
        assertEquals(5, captor.getValue().getRating());
        assertEquals("Great stay", captor.getValue().getComment());
    }

    @Test
    void createMyReviewAcceptsBookingReference() {
        ReviewResponse expected = ReviewResponse.builder().id(1L).rating(5).build();

        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(customer()));
        when(userRepository.findById(7L)).thenReturn(Optional.of(customer()));
        when(reservationRepository.findByBookingReferenceAndCustomerId("RS-20261229-ABC123", 7L))
                .thenReturn(Optional.of(reservation(ReservationStatus.COMPLETED)));
        when(reviewRepository.existsByReservationId(100L)).thenReturn(false);
        when(reviewRepository.save(any(Review.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(reviewMapper.toResponse(any(Review.class))).thenReturn(expected);

        CreateReviewRequest request = new CreateReviewRequest();
        request.setBookingReference("RS-20261229-ABC123");
        request.setRating(5);
        request.setComment("Great stay");

        assertSame(expected, reviewService.createMyReview(request));
        verify(reviewRepository).save(any(Review.class));
    }

    @Test
    void createMyReviewRejectsUnknownBookingReference() {
        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(customer()));
        when(userRepository.findById(7L)).thenReturn(Optional.of(customer()));
        when(reservationRepository.findByBookingReferenceAndCustomerId("RS-NOPE", 7L))
                .thenReturn(Optional.empty());

        CreateReviewRequest request = new CreateReviewRequest();
        request.setBookingReference("RS-NOPE");
        request.setRating(5);

        assertThrows(ResourceNotFoundException.class, () -> reviewService.createMyReview(request));
    }

    @Test
    void createMyReviewRejectsMissingReservationIdentifier() {
        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(customer()));
        when(userRepository.findById(7L)).thenReturn(Optional.of(customer()));

        CreateReviewRequest request = new CreateReviewRequest();
        request.setRating(5);

        assertThrows(com.hotel.hotel_reservation_system.exception.BadRequestException.class,
                () -> reviewService.createMyReview(request));
    }

    @Test
    void getPublicReviewsUsesPublishedStatus() {
        Review review = new Review();
        PublicReviewResponse response = PublicReviewResponse.builder().id(1L).rating(5).build();
        var pageable = PageRequest.of(0, 10);

        when(reviewRepository.findByStatusOrderByCreatedAtDesc(ReviewStatus.PUBLISHED, pageable))
                .thenReturn(new PageImpl<>(List.of(review)));
        when(reviewMapper.toPublicResponse(review)).thenReturn(response);

        PageResponse<PublicReviewResponse> result = reviewService.getPublicReviews(pageable);

        assertEquals(1, result.getItems().size());
        assertSame(response, result.getItems().getFirst());
        verify(reviewRepository).findByStatusOrderByCreatedAtDesc(ReviewStatus.PUBLISHED, pageable);
    }

    @Test
    void publishReviewSetsPublishedStatusAndNotifiesCustomer() {
        ReviewResponse expected = ReviewResponse.builder().id(1L).rating(5).status(ReviewStatus.PUBLISHED).build();
        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(moderator()));
        when(userRepository.findById(11L)).thenReturn(Optional.of(moderator()));
        when(reviewRepository.findById(1L)).thenReturn(Optional.of(review(ReviewStatus.PENDING)));
        when(reviewRepository.save(any(Review.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(reviewMapper.toResponse(any(Review.class))).thenReturn(expected);

        assertSame(expected, reviewService.publishReview(1L));

        ArgumentCaptor<Review> captor = ArgumentCaptor.forClass(Review.class);
        verify(reviewRepository).save(captor.capture());
        assertEquals(ReviewStatus.PUBLISHED, captor.getValue().getStatus());
        assertEquals(11L, captor.getValue().getReviewedBy().getId());
        assertNotNull(captor.getValue().getReviewedAt());
        verify(notificationService).notifyUser(
                eq(7L),
                eq(NotificationType.SYSTEM),
                eq("Review published"),
                eq("Your review has been published."),
                eq("REVIEW"),
                eq(1L)
        );
    }

    @Test
    void hideReviewSetsHiddenStatusAndNotifiesCustomer() {
        ReviewResponse expected = ReviewResponse.builder().id(1L).rating(5).status(ReviewStatus.HIDDEN).build();
        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(moderator()));
        when(userRepository.findById(11L)).thenReturn(Optional.of(moderator()));
        when(reviewRepository.findById(1L)).thenReturn(Optional.of(review(ReviewStatus.PUBLISHED)));
        when(reviewRepository.save(any(Review.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(reviewMapper.toResponse(any(Review.class))).thenReturn(expected);

        assertSame(expected, reviewService.hideReview(1L));

        ArgumentCaptor<Review> captor = ArgumentCaptor.forClass(Review.class);
        verify(reviewRepository).save(captor.capture());
        assertEquals(ReviewStatus.HIDDEN, captor.getValue().getStatus());
        verify(notificationService).notifyUser(
                eq(7L),
                eq(NotificationType.SYSTEM),
                eq("Review hidden"),
                eq("Your review is no longer publicly visible."),
                eq("REVIEW"),
                eq(1L)
        );
    }

    @Test
    void publishReviewRejectsAlreadyPublishedReview() {
        when(reviewRepository.findById(1L)).thenReturn(Optional.of(review(ReviewStatus.PUBLISHED)));

        assertThrows(ConflictException.class, () -> reviewService.publishReview(1L));
    }

    @Test
    void getPendingReviewsUsesPendingStatus() {
        Review review = review(ReviewStatus.PENDING);
        ReviewResponse response = ReviewResponse.builder().id(1L).rating(4).build();
        var pageable = PageRequest.of(0, 10);

        when(reviewRepository.findByStatusOrderByCreatedAtDesc(ReviewStatus.PENDING, pageable))
                .thenReturn(new PageImpl<>(List.of(review)));
        when(reviewMapper.toResponse(review)).thenReturn(response);

        PageResponse<ReviewResponse> result = reviewService.getPendingReviews(pageable);

        assertEquals(1, result.getItems().size());
        assertSame(response, result.getItems().getFirst());
    }

    private CreateReviewRequest reviewRequest() {
        CreateReviewRequest request = new CreateReviewRequest();
        request.setReservationId(100L);
        request.setRating(5);
        request.setComment("Great stay");
        return request;
    }

    private User customer() {
        User user = new User();
        user.setId(7L);
        user.setEmail("customer@example.com");
        user.setRole(UserRole.CUSTOMER);
        return user;
    }

    private User moderator() {
        User user = new User();
        user.setId(11L);
        user.setEmail("admin@example.com");
        user.setRole(UserRole.ADMIN);
        return user;
    }

    private Review review(ReviewStatus status) {
        Review review = new Review();
        review.setId(1L);
        review.setCustomer(customer());
        review.setRating(5);
        review.setComment("Great stay");
        review.setStatus(status);
        return review;
    }

    private Reservation reservation(ReservationStatus status) {
        return reservation(status, 7L);
    }

    private Reservation reservation(ReservationStatus status, Long customerId) {
        User owner = new User();
        owner.setId(customerId);

        Reservation reservation = new Reservation();
        reservation.setId(100L);
        reservation.setBookingReference("RS-TEST");
        reservation.setCustomer(owner);
        reservation.setStatus(status);
        reservation.setCheckInDate(LocalDate.now(ZoneOffset.UTC).plusDays(1));
        reservation.setCheckOutDate(LocalDate.now(ZoneOffset.UTC).plusDays(3));
        reservation.setTotalAmount(new BigDecimal("220.00"));
        return reservation;
    }
}
