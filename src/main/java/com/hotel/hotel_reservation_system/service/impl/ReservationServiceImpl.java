package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.request.reservation.CreateReservationRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationGuestRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationQuoteRequest;
import com.hotel.hotel_reservation_system.dto.response.reservation.PriceBreakdownResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationDetailResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationGuestResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationQuoteResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationResponse;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ForbiddenException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.mapper.ReservationMapper;
import com.hotel.hotel_reservation_system.model.Guest;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.ReservationGuest;
import com.hotel.hotel_reservation_system.model.ReservationGuestId;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.GuestRepository;
import com.hotel.hotel_reservation_system.repository.ReservationGuestRepository;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CurrentUserProvider;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.service.AvailabilityService;
import com.hotel.hotel_reservation_system.service.BookingPolicyService;
import com.hotel.hotel_reservation_system.service.ReservationPricingService;
import com.hotel.hotel_reservation_system.service.ReservationService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReservationServiceImpl implements ReservationService {

    private static final int HOLD_MINUTES = 15;

    private final ReservationRepository reservationRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final UserRepository userRepository;
    private final GuestRepository guestRepository;
    private final ReservationGuestRepository reservationGuestRepository;
    private final CurrentUserProvider currentUserProvider;
    private final BookingPolicyService bookingPolicyService;
    private final ReservationPricingService reservationPricingService;
    private final AvailabilityService availabilityService;
    private final ReservationMapper reservationMapper;

    @Override
    public ReservationQuoteResponse quote(ReservationQuoteRequest request) {
        bookingPolicyService.validateStayDates(request.getCheckInDate(), request.getCheckOutDate());
        bookingPolicyService.validateGuestCounts(request.getAdults(), request.getChildren());
        bookingPolicyService.validateRoomQuantity(request.getRoomQuantity());

        RoomType roomType = roomTypeRepository.findById(request.getRoomTypeId())
                .orElseThrow(() -> new ResourceNotFoundException("Room type not found"));
        validateCapacity(roomType, request.getAdults(), request.getChildren(), request.getRoomQuantity());

        long availableRooms = availabilityService.getAvailability(
                request.getRoomTypeId(),
                request.getCheckInDate(),
                request.getCheckOutDate()
        ).getAvailableRooms();
        if (availableRooms < request.getRoomQuantity()) {
            throw new ConflictException("Not enough rooms available for the selected dates");
        }

        PriceBreakdownResponse price = reservationPricingService.quote(request);
        return ReservationQuoteResponse.builder()
                .roomTypeId(roomType.getId())
                .checkInDate(request.getCheckInDate())
                .checkOutDate(request.getCheckOutDate())
                .adults(request.getAdults())
                .children(request.getChildren())
                .roomQuantity(request.getRoomQuantity())
                .availableRooms(availableRooms)
                .price(price)
                .build();
    }

    @Override
    @Transactional
    public ReservationResponse create(CreateReservationRequest request) {
        CustomUserDetails principal = requirePrincipal();

        bookingPolicyService.validateStayDates(request.getCheckInDate(), request.getCheckOutDate());
        bookingPolicyService.validateGuestCounts(request.getAdults(), request.getChildren());
        bookingPolicyService.validateRoomQuantity(request.getRoomQuantity());

        ReservationGuestRequest guestRequest = request.getGuest();
        if (guestRequest == null) {
            throw new BadRequestException("Guest details are required");
        }
        validateGuestRequest(guestRequest);

        return createReservation(request, principal.getId(), guestRequest, request.getIdempotencyKey());
    }

    @Override
    public ReservationDetailResponse findByReference(String bookingReference) {
        CustomUserDetails principal = requirePrincipal();
        Reservation reservation = findReservation(bookingReference);
        requireCanView(reservation, principal);

        ReservationGuestResponse guest = reservationGuestRepository
                .findPrimaryByReservationId(reservation.getId())
                .map(link -> reservationMapper.toGuestResponse(link.getGuest()))
                .orElse(null);
        return reservationMapper.toDetailResponse(reservation, guest);
    }

    private ReservationResponse createReservation(
            CreateReservationRequest request,
            Long customerId,
            ReservationGuestRequest guestRequest,
            String idempotencyKey
    ) {
        RoomType roomType = roomTypeRepository.findByIdForUpdate(request.getRoomTypeId())
                .orElseThrow(() -> new ResourceNotFoundException("Room type not found"));
        User customer = userRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));
        if (!roomType.isActive()) {
            throw new BadRequestException("Room type is not active");
        }
        if (idempotencyKey != null) {
            Optional<Reservation> existing = reservationRepository.findByCustomerIdAndIdempotencyKey(
                    customer.getId(),
                    idempotencyKey
            );
            if (existing.isPresent()) {
                return reservationMapper.toResponse(existing.get());
            }
        }
        validateCapacity(roomType, request.getAdults(), request.getChildren(), request.getRoomQuantity());

        long availableRooms = availabilityService.getAvailability(
                roomType.getId(),
                request.getCheckInDate(),
                request.getCheckOutDate()
        ).getAvailableRooms();
        if (availableRooms < request.getRoomQuantity()) {
            throw new ConflictException("Not enough rooms available for the selected dates");
        }

        PriceBreakdownResponse price = reservationPricingService.calculatePrice(
                roomType.getId(),
                request.getCheckInDate(),
                request.getCheckOutDate(),
                request.getRoomQuantity()
        );

        Reservation reservation = reservationMapper.toEntity(request, customer, roomType);
        reservationMapper.applyPrice(reservation, price);
        reservation.setBookingReference(generateBookingReference());
        reservation.setPendingExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(HOLD_MINUTES));
        reservation.setCreatedBy(customer);

        Reservation saved = saveReservation(reservation, customer, idempotencyKey);
        savePrimaryGuest(saved, guestRequest);
        return reservationMapper.toResponse(saved);
    }

    private void validateCapacity(
            RoomType roomType,
            Integer adults,
            Integer children,
            Integer roomQuantity
    ) {
        if (roomType.getMaxOccupancy() == null || roomType.getMaxOccupancy() < 1) {
            throw new BadRequestException("Room type capacity is not configured");
        }
        if (adults + children > roomType.getMaxOccupancy() * roomQuantity) {
            throw new BadRequestException("Guest count exceeds room capacity");
        }
    }

    private Reservation saveReservation(Reservation reservation, User customer, String idempotencyKey) {
        try {
            return reservationRepository.saveAndFlush(reservation);
        } catch (DataIntegrityViolationException exception) {
            if (idempotencyKey != null) {
                return reservationRepository.findByCustomerIdAndIdempotencyKey(
                                customer.getId(),
                                idempotencyKey
                        )
                        .orElseThrow(() -> exception);
            }
            throw exception;
        }
    }

    private void savePrimaryGuest(
            Reservation reservation,
            ReservationGuestRequest request
    ) {
        Guest guest = new Guest();
        guest.setFullName(request.getFullName().trim());
        guest.setEmail(request.getEmail().trim());
        guest.setPhone(request.getPhone().trim());
        Guest savedGuest = guestRepository.save(guest);

        ReservationGuest reservationGuest = new ReservationGuest();
        reservationGuest.setId(new ReservationGuestId(reservation.getId(), savedGuest.getId()));
        reservationGuest.setReservation(reservation);
        reservationGuest.setGuest(savedGuest);
        reservationGuest.setIsPrimary(true);
        reservationGuestRepository.save(reservationGuest);
    }

    private Reservation findReservation(String bookingReference) {
        return reservationRepository.findByBookingReference(bookingReference)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
    }

    private CustomUserDetails requirePrincipal() {
        return currentUserProvider.principal()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));
    }

    private boolean isAdmin(CustomUserDetails principal) {
        return principal.getRole() == UserRole.ADMIN || principal.getRole() == UserRole.SUPER_ADMIN;
    }

    private boolean isStaffWithDuty(CustomUserDetails principal, StaffDuty duty) {
        return principal.getRole() == UserRole.STAFF && principal.getDuty() == duty;
    }

    private void requireCanView(Reservation reservation, CustomUserDetails principal) {
        if (isAdmin(principal)
                || isStaffWithDuty(principal, StaffDuty.FRONT_DESK)
                || isStaffWithDuty(principal, StaffDuty.HOUSEKEEPING)
                || isOwner(reservation, principal)) {
            return;
        }
        throw new ForbiddenException("You cannot access this reservation");
    }

    private boolean isOwner(Reservation reservation, CustomUserDetails principal) {
        return principal.getRole() == UserRole.CUSTOMER
                && reservation.getCustomer().getId().equals(principal.getId());
    }

    private void validateGuestRequest(ReservationGuestRequest request) {
        if (!StringUtils.hasText(request.getFullName())) {
            throw new BadRequestException("Guest full name is required");
        }
        if (!StringUtils.hasText(request.getEmail()) || !request.getEmail().contains("@")) {
            throw new BadRequestException("Valid guest email is required");
        }
        if (!StringUtils.hasText(request.getPhone())) {
            throw new BadRequestException("Guest phone is required");
        }
    }

    private String generateBookingReference() {
        String date = LocalDate.now(ZoneOffset.UTC).format(DateTimeFormatter.BASIC_ISO_DATE);
        String reference;
        do {
            String random = UUID.randomUUID().toString()
                    .replace("-", "")
                    .substring(0, 8)
                    .toUpperCase(Locale.ROOT);
            reference = "RS-" + date + "-" + random;
        } while (reservationRepository.existsByBookingReference(reference));
        return reference;
    }
}
