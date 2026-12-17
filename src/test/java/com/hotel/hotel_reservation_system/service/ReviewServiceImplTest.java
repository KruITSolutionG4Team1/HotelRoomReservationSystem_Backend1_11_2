package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.review.CreateReviewRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.review.PublicReviewResponse;
import com.hotel.hotel_reservation_system.dto.response.review.ReviewResponse;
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
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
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
