package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.config.ReservationOperationsProperties;
import com.hotel.hotel_reservation_system.dto.request.reservation.CreateReservationRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationGuestRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationQuoteRequest;
import com.hotel.hotel_reservation_system.dto.response.availability.AvailabilityInfoResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.PriceBreakdownResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationResponse;
import com.hotel.hotel_reservation_system.dto.request.reservation.FrontDeskReservationSearchRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskReservationSummaryResponse;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ForbiddenException;
import com.hotel.hotel_reservation_system.mapper.ReservationMapper;
import com.hotel.hotel_reservation_system.model.ReservationGuest;
import com.hotel.hotel_reservation_system.model.Guest;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.GuestRepository;
import com.hotel.hotel_reservation_system.repository.ReservationGuestRepository;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.ReservationStatusHistoryRepository;
import com.hotel.hotel_reservation_system.repository.RoomRepository;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CurrentUserProvider;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.service.impl.ReservationServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ReservationServiceImplTest {

    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private RoomTypeRepository roomTypeRepository;
    @Mock
    private RoomRepository roomRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private GuestRepository guestRepository;
    @Mock
    private ReservationGuestRepository reservationGuestRepository;
    @Mock
    private ReservationStatusHistoryRepository reservationStatusHistoryRepository;
    @Mock
    private CurrentUserProvider currentUserProvider;
    @Mock
    private BookingPolicyService bookingPolicyService;
    @Mock
    private ReservationPricingService reservationPricingService;
    @Mock
    private AvailabilityService availabilityService;
    @Mock
    private NotificationService notificationService;
    @Mock
    private ReservationOperationsProperties operationsProperties;
    @Mock
    private ReservationMapper reservationMapper;

    @InjectMocks
    private ReservationServiceImpl reservationService;

    @Test
    void createLocksRoomTypeAndPersistsReservationGuestAndHistory() {
        CreateReservationRequest request = createRequest();
        User customer = customer();
        RoomType roomType = roomType();
        Reservation reservation = reservation();
        PriceBreakdownResponse price = price();
        ReservationResponse expected = ReservationResponse.builder().bookingReference("RS-TEST").build();
        Guest savedGuest = new Guest();
        savedGuest.setId(11L);

        when(currentUserProvider.principal()).thenReturn(Optional.of(new CustomUserDetails(customer)));
        when(operationsProperties.getHoldMinutes()).thenReturn(15);
        when(userRepository.findById(7L)).thenReturn(Optional.of(customer));
        when(roomTypeRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(roomType));
        when(availabilityService.getAvailability(
                1L,
                request.getCheckInDate(),
                request.getCheckOutDate()
        )).thenReturn(AvailabilityInfoResponse.builder().availableRooms(5).build());
        when(reservationPricingService.calculatePrice(
                1L,
                request.getCheckInDate(),
                request.getCheckOutDate(),
                1
        )).thenReturn(price);
        when(reservationMapper.toEntity(request, customer, roomType)).thenReturn(reservation);
        when(reservationRepository.existsByBookingReference(anyString())).thenReturn(false);
        when(reservationRepository.saveAndFlush(reservation)).thenReturn(reservation);
        when(guestRepository.save(any(Guest.class))).thenReturn(savedGuest);
        when(reservationMapper.toResponse(reservation)).thenReturn(expected);

        assertSame(expected, reservationService.create(request));

        verify(roomTypeRepository).findByIdForUpdate(1L);
        verify(reservationGuestRepository).save(any());
        verify(reservationStatusHistoryRepository).save(any());
        assertNotNull(reservation.getBookingReference());
        assertNotNull(reservation.getPendingExpiresAt());
    }

    @Test
    void createRejectsReservationWhenOverlapLeavesInsufficientRooms() {
        CreateReservationRequest request = createRequest();
        User customer = customer();

        when(currentUserProvider.principal()).thenReturn(Optional.of(new CustomUserDetails(customer)));
        when(userRepository.findById(7L)).thenReturn(Optional.of(customer));
        when(roomTypeRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(roomType()));
        when(availabilityService.getAvailability(
                1L,
                request.getCheckInDate(),
                request.getCheckOutDate()
        )).thenReturn(AvailabilityInfoResponse.builder().availableRooms(0).build());

        assertThrows(ConflictException.class, () -> reservationService.create(request));
        verify(reservationRepository, never()).saveAndFlush(any());
    }

    @Test
    void duplicateIdempotencyKeyReturnsExistingReservation() {
        CreateReservationRequest request = createRequest();
        String key = UUID.randomUUID().toString();
        request.setIdempotencyKey(key);
        User customer = customer();
        Reservation existing = reservation();
        ReservationResponse expected = ReservationResponse.builder().bookingReference("RS-EXISTING").build();

        when(currentUserProvider.principal()).thenReturn(Optional.of(new CustomUserDetails(customer)));
        when(userRepository.findById(7L)).thenReturn(Optional.of(customer));
        when(roomTypeRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(roomType()));
        when(reservationRepository.findByCustomerIdAndIdempotencyKey(7L, key)).thenReturn(Optional.of(existing));
        when(reservationMapper.toResponse(existing)).thenReturn(expected);

        assertSame(expected, reservationService.create(request));
        verify(roomTypeRepository).findByIdForUpdate(1L);
        verify(reservationRepository, never()).saveAndFlush(any());
    }

    @Test
    void quoteRejectsInsufficientAvailability() {
        ReservationQuoteRequest request = new ReservationQuoteRequest();
        request.setRoomTypeId(1L);
        request.setCheckInDate(LocalDate.now(ZoneOffset.UTC).plusDays(1));
        request.setCheckOutDate(LocalDate.now(ZoneOffset.UTC).plusDays(3));
        request.setAdults(2);
        request.setChildren(0);
        request.setRoomQuantity(1);

        when(roomTypeRepository.findById(1L)).thenReturn(Optional.of(roomType()));
        when(availabilityService.getAvailability(
                1L,
                request.getCheckInDate(),
                request.getCheckOutDate()
        )).thenReturn(AvailabilityInfoResponse.builder().availableRooms(0).build());

        assertThrows(ConflictException.class, () -> reservationService.quote(request));
        verify(reservationPricingService, never()).quote(any());
    }

    @Test
    void checkOutRequiresCheckedInReservation() {
        Reservation reservation = reservation();
        reservation.setStatus(ReservationStatus.CONFIRMED);
        reservation.setBookingReference("RS-TEST");

        when(currentUserProvider.principal()).thenReturn(Optional.of(new CustomUserDetails(staff())));
        when(reservationRepository.findByBookingReferenceForUpdate("RS-TEST")).thenReturn(Optional.of(reservation));

        assertThrows(ConflictException.class, () -> reservationService.checkOut("RS-TEST"));
    }

    @Test
    void completeRequiresCheckedOutReservation() {
        Reservation reservation = reservation();
        reservation.setStatus(ReservationStatus.CHECKED_IN);
        reservation.setBookingReference("RS-TEST");

        when(currentUserProvider.principal()).thenReturn(Optional.of(new CustomUserDetails(staff())));
        when(reservationRepository.findByBookingReferenceForUpdate("RS-TEST")).thenReturn(Optional.of(reservation));

        assertThrows(ConflictException.class, () -> reservationService.complete("RS-TEST"));
    }

    @Test
    void checkOutAndCompletePersistTransitions() {
        Reservation reservation = reservation();
        reservation.setStatus(ReservationStatus.CHECKED_IN);
        reservation.setBookingReference("RS-TEST");
        reservation.setRoomType(roomType());
        reservation.setCustomer(customer());

        when(currentUserProvider.principal()).thenReturn(Optional.of(new CustomUserDetails(staff())));
        when(reservationRepository.findByBookingReferenceForUpdate("RS-TEST")).thenReturn(Optional.of(reservation));
        when(userRepository.findById(9L)).thenReturn(Optional.of(staff()));
        when(reservationGuestRepository.findPrimaryByReservationId(any())).thenReturn(Optional.empty());
        when(reservationStatusHistoryRepository.findByReservationIdOrderByCreatedAtAsc(any())).thenReturn(java.util.List.of());
        when(reservationMapper.toDetailResponse(any(), any(), any())).thenReturn(com.hotel.hotel_reservation_system.dto.response.reservation.ReservationDetailResponse.builder().bookingReference("RS-TEST").build());

        reservationService.checkOut("RS-TEST");
        assertEquals(ReservationStatus.CHECKED_OUT, reservation.getStatus());

        reservation.setStatus(ReservationStatus.CHECKED_OUT);
        reservationService.complete("RS-TEST");
        assertEquals(ReservationStatus.COMPLETED, reservation.getStatus());
        verify(notificationService, org.mockito.Mockito.atLeast(2)).notifyUser(any(), any(), any(), any(), any(), any());
    }

    private CreateReservationRequest createRequest() {
        CreateReservationRequest request = new CreateReservationRequest();
        request.setRoomTypeId(1L);
        request.setCheckInDate(LocalDate.now(ZoneOffset.UTC).plusDays(1));
        request.setCheckOutDate(LocalDate.now(ZoneOffset.UTC).plusDays(3));
        request.setAdults(2);
        request.setChildren(0);
        request.setRoomQuantity(1);
        ReservationGuestRequest guest = new ReservationGuestRequest();
        guest.setFullName("Jane Doe");
        guest.setEmail("jane@example.com");
        guest.setPhone("+15551234567");
        request.setGuest(guest);
        return request;
    }

    private User customer() {
        User user = new User();
        user.setId(7L);
        user.setEmail("customer@example.com");
        user.setRole(UserRole.CUSTOMER);
        return user;
    }

    private User staff() {
        User user = new User();
        user.setId(9L);
        user.setEmail("staff@example.com");
        user.setRole(UserRole.STAFF);
        user.setStaffDuty(com.hotel.hotel_reservation_system.enums.StaffDuty.FRONT_DESK);
        return user;
    }

    private RoomType roomType() {
        RoomType roomType = new RoomType();
        roomType.setId(1L);
        roomType.setName("Deluxe King");
        roomType.setBasePrice(new BigDecimal("100.00"));
        roomType.setMaxOccupancy(4);
        roomType.setActive(true);
        return roomType;
    }

    private Reservation reservation() {
        Reservation reservation = new Reservation();
        reservation.setStatus(ReservationStatus.PENDING);
        return reservation;
    }

    private PriceBreakdownResponse price() {
        return PriceBreakdownResponse.builder()
                .nights(2)
                .rooms(1)
                .nightlyRate(new BigDecimal("100.00"))
                .subtotal(new BigDecimal("200.00"))
                .additionalFees(BigDecimal.ZERO)
                .discountAmount(BigDecimal.ZERO)
                .taxRate(new BigDecimal("0.10"))
                .taxAmount(new BigDecimal("20.00"))
                .totalAmount(new BigDecimal("220.00"))
                .currency("USD")
                .build();
    }


    @Test
    void searchFrontDeskReturnsMappedPageForStaff() {
        FrontDeskReservationSearchRequest request = new FrontDeskReservationSearchRequest();
        request.setBookingReference("RS-1");
        request.setStatus(ReservationStatus.CONFIRMED);

        User staff = new User();
        staff.setId(99L);
        staff.setEmail("frontdesk@example.com");
        staff.setRole(UserRole.STAFF);
        staff.setStaffDuty(StaffDuty.FRONT_DESK);

        Reservation reservation = reservation();
        reservation.setId(10L);
        Guest guest = new Guest();
        guest.setId(11L);
        guest.setFullName("Jane Doe");
        ReservationGuest rg = new ReservationGuest();
        rg.setReservation(reservation);
        rg.setGuest(guest);
        rg.setIsPrimary(true);

        FrontDeskReservationSummaryResponse summary = FrontDeskReservationSummaryResponse.builder()
                .bookingReference("RS-TEST")
                .status(ReservationStatus.CONFIRMED)
                .primaryGuestName("Jane Doe")
                .build();
        Page<Reservation> page = new PageImpl<>(List.of(reservation), request.toPageable(), 1);

        when(currentUserProvider.principal()).thenReturn(Optional.of(new CustomUserDetails(staff)));
        when(reservationRepository.findAll(any(Specification.class), any(Pageable.class))).thenReturn(page);
        when(reservationGuestRepository.findPrimaryByReservationIds(List.of(10L))).thenReturn(List.of(rg));
        when(reservationMapper.toFrontDeskSummary(reservation, guest)).thenReturn(summary);

        PageResponse<FrontDeskReservationSummaryResponse> result = reservationService.searchFrontDesk(request);

        assertEquals(1, result.getTotalItems());
        assertEquals("RS-TEST", result.getItems().get(0).getBookingReference());
        assertEquals("Jane Doe", result.getItems().get(0).getPrimaryGuestName());
    }

    @Test
    void searchFrontDeskRejectsCustomer() {
        FrontDeskReservationSearchRequest request = new FrontDeskReservationSearchRequest();
        when(currentUserProvider.principal()).thenReturn(Optional.of(new CustomUserDetails(customer())));

        assertThrows(ForbiddenException.class, () -> reservationService.searchFrontDesk(request));
        verify(reservationRepository, never()).findAll(any(Specification.class), any(Pageable.class));
    }
}
