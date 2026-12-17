package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.reservation.CancelReservationRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationGuestRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.UpdateReservationRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.BookingCancellationResultResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.BookingModificationResultResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.MyReservationDetailResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.MyReservationSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.PriceBreakdownResponse;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.mapper.ReservationMapper;
import com.hotel.hotel_reservation_system.model.Guest;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.ReservationGuest;
import com.hotel.hotel_reservation_system.model.ReservationGuestId;
import com.hotel.hotel_reservation_system.model.ReservationStatusHistory;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.GuestRepository;
import com.hotel.hotel_reservation_system.repository.PaymentRepository;
import com.hotel.hotel_reservation_system.repository.ReservationGuestRepository;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.ReservationStatusHistoryRepository;
import com.hotel.hotel_reservation_system.repository.RoomRepository;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CurrentUserProvider;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.service.impl.CustomerReservationServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CustomerReservationServiceImplTest {

    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private ReservationStatusHistoryRepository reservationStatusHistoryRepository;
    @Mock
    private ReservationGuestRepository reservationGuestRepository;
    @Mock
    private GuestRepository guestRepository;
    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private RoomRepository roomRepository;
    @Mock
    private RoomTypeRepository roomTypeRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private CurrentUserProvider currentUserProvider;
    @Mock
    private BookingPolicyService bookingPolicyService;
    @Mock
    private ReservationPricingService reservationPricingService;
    @Mock
    private ReservationModificationPolicy modificationPolicy;
    @Mock
    private ReservationCancellationPolicy cancellationPolicy;
    @Mock
    private NotificationService notificationService;
    @Mock
    private ReservationMapper reservationMapper;

    @InjectMocks
    private CustomerReservationServiceImpl customerReservationService;

    @Test
    void getMyReservationsUsesAuthenticatedCustomerId() {
        Pageable pageable = PageRequest.of(0, 10);
        Reservation reservation = reservation(ReservationStatus.CONFIRMED);
        MyReservationSummaryResponse summary = MyReservationSummaryResponse.builder()
                .bookingReference(reservation.getBookingReference())
                .build();

        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(customer()));
        when(reservationRepository.findByCustomerIdOrderByCreatedAtDesc(7L, pageable))
                .thenReturn(new PageImpl<>(List.of(reservation)));
        when(reservationMapper.toMySummary(reservation)).thenReturn(summary);

        PageResponse<MyReservationSummaryResponse> response =
                customerReservationService.getMyReservations(null, pageable);

        assertEquals(1, response.getItems().size());
        assertSame(summary, response.getItems().getFirst());
        verify(reservationRepository).findByCustomerIdOrderByCreatedAtDesc(7L, pageable);
    }

    @Test
    void getMyReservationRejectsAnotherCustomersBooking() {
        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(customer()));
        when(reservationRepository.findByBookingReferenceAndCustomerId("RS-OTHER", 7L))
                .thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class,
                () -> customerReservationService.getMyReservation("RS-OTHER"));
    }

    @Test
    void cancelMyReservationUsesConfiguredPolicyAndPreservesHistory() {
        Reservation reservation = reservation(ReservationStatus.CONFIRMED);
        ReservationCancellationPolicy.CancellationDecision decision =
                ReservationCancellationPolicy.CancellationDecision.eligible(
                        new BigDecimal("10.00"), new BigDecimal("22.00"), true);

        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(customer()));
        when(reservationRepository.findByBookingReferenceAndCustomerIdForUpdate("RS-TEST", 7L))
                .thenReturn(Optional.of(reservation));
        when(cancellationPolicy.evaluate(reservation)).thenReturn(decision);
        when(userRepository.findById(7L)).thenReturn(Optional.of(customer()));
        when(reservationRepository.save(reservation)).thenReturn(reservation);
        when(reservationStatusHistoryRepository.findByReservationIdOrderByCreatedAtAsc(reservation.getId()))
                .thenReturn(List.of());
        when(reservationGuestRepository.findPrimaryByReservationId(reservation.getId()))
                .thenReturn(Optional.empty());
        when(paymentRepository.findByReservationIdOrderByCreatedAtDesc(reservation.getId()))
                .thenReturn(List.of());
        when(reservationMapper.toMyDetail(any(), any(), any(), any()))
                .thenReturn(MyReservationDetailResponse.builder().bookingReference("RS-TEST").build());

        BookingCancellationResultResponse response = customerReservationService.cancelMyReservation(
                "RS-TEST", cancelRequest());

        assertEquals(ReservationStatus.CANCELED, reservation.getStatus());
        assertEquals("Guest canceled", reservation.getCancellationReason());
        assertEquals(new BigDecimal("22.00"), response.getFeeAmount());
        assertTrue(response.isRefundEligible());
        assertEquals("RS-TEST", response.getReservation().getBookingReference());

        ArgumentCaptor<ReservationStatusHistory> historyCaptor = ArgumentCaptor.forClass(ReservationStatusHistory.class);
        verify(reservationStatusHistoryRepository).save(historyCaptor.capture());
        assertEquals(ReservationStatus.CONFIRMED, historyCaptor.getValue().getPreviousStatus());
        assertEquals(ReservationStatus.CANCELED, historyCaptor.getValue().getNewStatus());
        verify(notificationService).notifyUser(any(), any(), any(), any(), any(), any());
    }

    @Test
    void modifyReservationRecalculatesPriceAppliesChangesAndUpdatesGuest() {
        Reservation reservation = reservation(ReservationStatus.CONFIRMED);
        UpdateReservationRequest request = modificationRequest();
        request.setGuest(guestRequest());
        PriceBreakdownResponse previousPrice = price("100.00", "220.00");
        PriceBreakdownResponse newPrice = price("120.00", "264.00");
        ReservationGuest primaryGuest = primaryGuest(reservation);

        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(customer()));
        when(reservationRepository.findByBookingReferenceAndCustomerIdForUpdate("RS-TEST", 7L))
                .thenReturn(Optional.of(reservation));
        when(modificationPolicy.ineligibleReason(reservation, request)).thenReturn(null);
        when(roomTypeRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(roomType()));
        when(roomRepository.countEligibleRooms(org.mockito.ArgumentMatchers.eq(1L), anyCollection()))
                .thenReturn(3L);
        when(reservationRepository.sumBlockingRoomQuantityExcludingReservation(
                org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.eq(100L),
                anyCollection(),
                any(),
                any(),
                any()
        )).thenReturn(0L);
        when(reservationPricingService.calculatePrice(
                1L, request.getCheckInDate(), request.getCheckOutDate(), request.getRoomQuantity()))
                .thenReturn(newPrice);
        when(reservationMapper.toPriceBreakdown(reservation)).thenReturn(previousPrice);
        when(userRepository.findById(7L)).thenReturn(Optional.of(customer()));
        when(reservationGuestRepository.findPrimaryByReservationId(reservation.getId()))
                .thenReturn(Optional.of(primaryGuest));
        when(guestRepository.save(primaryGuest.getGuest())).thenReturn(primaryGuest.getGuest());
        when(reservationRepository.save(reservation)).thenReturn(reservation);
        when(reservationStatusHistoryRepository.findByReservationIdOrderByCreatedAtAsc(reservation.getId()))
                .thenReturn(List.of());
        when(paymentRepository.findByReservationIdOrderByCreatedAtDesc(reservation.getId()))
                .thenReturn(List.of());
        when(reservationMapper.toMyDetail(any(), any(), any(), any()))
                .thenReturn(MyReservationDetailResponse.builder().bookingReference("RS-TEST").build());

        BookingModificationResultResponse response =
                customerReservationService.modifyReservation("RS-TEST", request);

        assertTrue(response.isEligible());
        assertTrue(response.isApplied());
        assertSame(previousPrice, response.getPreviousPrice());
        assertSame(newPrice, response.getNewPrice());
        assertEquals(request.getCheckInDate(), reservation.getCheckInDate());
        assertEquals(request.getCheckOutDate(), reservation.getCheckOutDate());
        assertEquals(request.getAdults(), reservation.getAdults());
        assertEquals(request.getRoomQuantity(), reservation.getRoomQuantity());
        assertEquals("Updated Guest", primaryGuest.getGuest().getFullName());
        verify(reservationMapper).applyPrice(reservation, newPrice);
        verify(reservationStatusHistoryRepository).save(any(ReservationStatusHistory.class));
        verify(notificationService).notifyUser(any(), any(), any(), any(), any(), any());
    }

    @Test
    void previewModificationDoesNotSaveReservation() {
        Reservation reservation = reservation(ReservationStatus.CONFIRMED);
        UpdateReservationRequest request = modificationRequest();

        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(customer()));
        when(reservationRepository.findByBookingReferenceAndCustomerId("RS-TEST", 7L))
                .thenReturn(Optional.of(reservation));
        when(modificationPolicy.ineligibleReason(reservation, request)).thenReturn(null);
        when(roomTypeRepository.findById(1L)).thenReturn(Optional.of(roomType()));
        when(roomRepository.countEligibleRooms(org.mockito.ArgumentMatchers.eq(1L), anyCollection()))
                .thenReturn(3L);
        when(reservationRepository.sumBlockingRoomQuantityExcludingReservation(
                org.mockito.ArgumentMatchers.eq(1L),
                org.mockito.ArgumentMatchers.eq(100L),
                anyCollection(),
                any(),
                any(),
                any()
        )).thenReturn(0L);
        when(reservationPricingService.calculatePrice(
                1L, request.getCheckInDate(), request.getCheckOutDate(), request.getRoomQuantity()))
                .thenReturn(price("120.00", "264.00"));
        when(reservationMapper.toPriceBreakdown(reservation)).thenReturn(price("100.00", "220.00"));
        when(reservationStatusHistoryRepository.findByReservationIdOrderByCreatedAtAsc(reservation.getId()))
                .thenReturn(List.of());
        when(reservationGuestRepository.findPrimaryByReservationId(reservation.getId()))
                .thenReturn(Optional.empty());
        when(paymentRepository.findByReservationIdOrderByCreatedAtDesc(reservation.getId()))
                .thenReturn(List.of());
        when(reservationMapper.toMyDetail(any(), any(), any(), any()))
                .thenReturn(MyReservationDetailResponse.builder().bookingReference("RS-TEST").build());

        BookingModificationResultResponse response =
                customerReservationService.previewModification("RS-TEST", request);

        assertTrue(response.isEligible());
        assertTrue(!response.isApplied());
        verify(reservationRepository, never()).save(any(Reservation.class));
    }

    @Test
    void modifyReservationRejectsIneligibleReservation() {
        Reservation reservation = reservation(ReservationStatus.CHECKED_IN);
        UpdateReservationRequest request = modificationRequest();

        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(customer()));
        when(reservationRepository.findByBookingReferenceAndCustomerIdForUpdate("RS-TEST", 7L))
                .thenReturn(Optional.of(reservation));
        when(modificationPolicy.ineligibleReason(reservation, request))
                .thenReturn("Reservation cannot be modified in its current status");

        assertThrows(ConflictException.class,
                () -> customerReservationService.modifyReservation("RS-TEST", request));
        verify(reservationRepository, never()).save(any(Reservation.class));
    }

    private User customer() {
        User user = new User();
        user.setId(7L);
        user.setEmail("customer@example.com");
        user.setRole(UserRole.CUSTOMER);
        return user;
    }

    private RoomType roomType() {
        RoomType roomType = new RoomType();
        roomType.setId(1L);
        roomType.setName("Deluxe King");
        roomType.setMaxOccupancy(4);
        roomType.setActive(true);
        return roomType;
    }

    private Reservation reservation(ReservationStatus status) {
        Reservation reservation = new Reservation();
        reservation.setId(100L);
        reservation.setBookingReference("RS-TEST");
        reservation.setCustomer(customer());
        reservation.setRoomType(roomType());
        reservation.setStatus(status);
        reservation.setCheckInDate(LocalDate.now(ZoneOffset.UTC).plusDays(3));
        reservation.setCheckOutDate(LocalDate.now(ZoneOffset.UTC).plusDays(5));
        reservation.setAdults(1);
        reservation.setChildren(0);
        reservation.setGuestCount(1);
        reservation.setRoomQuantity(1);
        reservation.setTotalAmount(new BigDecimal("220.00"));
        reservation.setCurrency("USD");
        return reservation;
    }

    private UpdateReservationRequest modificationRequest() {
        UpdateReservationRequest request = new UpdateReservationRequest();
        request.setCheckInDate(LocalDate.now(ZoneOffset.UTC).plusDays(4));
        request.setCheckOutDate(LocalDate.now(ZoneOffset.UTC).plusDays(6));
        request.setAdults(2);
        request.setChildren(0);
        request.setRoomQuantity(1);
        request.setReason("Travel dates changed");
        return request;
    }

    private ReservationGuestRequest guestRequest() {
        ReservationGuestRequest request = new ReservationGuestRequest();
        request.setFullName("Updated Guest");
        request.setEmail("guest@example.com");
        request.setPhone("+85512345678");
        return request;
    }

    private ReservationGuest primaryGuest(Reservation reservation) {
        Guest guest = new Guest();
        guest.setId(11L);
        guest.setFullName("Original Guest");
        guest.setEmail("guest@example.com");
        guest.setPhone("+85512345678");
        ReservationGuest link = new ReservationGuest();
        link.setId(new ReservationGuestId(reservation.getId(), guest.getId()));
        link.setReservation(reservation);
        link.setGuest(guest);
        link.setIsPrimary(true);
        return link;
    }

    private CancelReservationRequest cancelRequest() {
        CancelReservationRequest request = new CancelReservationRequest();
        request.setReason("Guest canceled");
        return request;
    }

    private PriceBreakdownResponse price(String nightlyRate, String totalAmount) {
        return PriceBreakdownResponse.builder()
                .nights(2)
                .rooms(1)
                .nightlyRate(new BigDecimal(nightlyRate))
                .subtotal(new BigDecimal(nightlyRate).multiply(BigDecimal.valueOf(2)))
                .additionalFees(BigDecimal.ZERO)
                .discountAmount(BigDecimal.ZERO)
                .taxRate(new BigDecimal("0.10"))
                .taxAmount(BigDecimal.ZERO)
                .totalAmount(new BigDecimal(totalAmount))
                .currency("USD")
                .build();
    }
}
