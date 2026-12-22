package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.config.ReservationOperationsProperties;
import com.hotel.hotel_reservation_system.dto.request.reservation.CreateReservationRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationGuestRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationQuoteRequest;
import com.hotel.hotel_reservation_system.dto.response.reservation.PriceBreakdownResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationDetailResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationGuestResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationQuoteResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationResponse;

import com.hotel.hotel_reservation_system.dto.request.reservation.FrontDeskReservationSearchRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskReservationSummaryResponse;
import com.hotel.hotel_reservation_system.enums.NotificationType;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.RoomStatus;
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
import com.hotel.hotel_reservation_system.model.ReservationStatusHistory;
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
import com.hotel.hotel_reservation_system.service.AvailabilityService;
import com.hotel.hotel_reservation_system.service.BookingPolicyService;
import com.hotel.hotel_reservation_system.service.ReservationPricingService;
import com.hotel.hotel_reservation_system.service.NotificationService;
import com.hotel.hotel_reservation_system.service.ReservationService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;

import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReservationServiceImpl implements ReservationService {

    private final ReservationRepository reservationRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final RoomRepository roomRepository;
    private final UserRepository userRepository;
    private final GuestRepository guestRepository;
    private final ReservationGuestRepository reservationGuestRepository;
    private final ReservationStatusHistoryRepository reservationStatusHistoryRepository;
    private final CurrentUserProvider currentUserProvider;
    private final BookingPolicyService bookingPolicyService;
    private final ReservationPricingService reservationPricingService;
    private final AvailabilityService availabilityService;
    private final NotificationService notificationService;
    private final ReservationOperationsProperties operationsProperties;
    private final ReservationMapper reservationMapper;

    @Override
    public ReservationQuoteResponse quote(ReservationQuoteRequest request) {
        bookingPolicyService.validateStayDates(request.getCheckInDate(), request.getCheckOutDate());
        bookingPolicyService.validateGuestCounts(request.getAdults(), request.getChildren());
        bookingPolicyService.validateRoomQuantity(request.getRoomQuantity());

        RoomType roomType = roomTypeRepository.findById(request.getRoomTypeId())
                .orElseThrow(() -> new ResourceNotFoundException("Room type not found"));
        bookingPolicyService.validateRoomCapacity(
                roomType.getMaxOccupancy(),
                request.getAdults(),
                request.getChildren(),
                request.getRoomQuantity()
        );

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
    public PageResponse<FrontDeskReservationSummaryResponse> searchFrontDesk(FrontDeskReservationSearchRequest request) {
        CustomUserDetails principal = requirePrincipal();
        requireOperationalStaff(principal);
        Specification<Reservation> spec = buildFrontDeskSearchSpecification(request);
        Page<Reservation> page = reservationRepository.findAll(spec, request.toPageable());
        List<Long> ids = page.getContent().stream().map(Reservation::getId).toList();
        java.util.Map<Long, Guest> primaryGuests = ids.isEmpty()
                ? java.util.Map.of()
                : reservationGuestRepository.findPrimaryByReservationIds(ids).stream()
                    .collect(java.util.stream.Collectors.toMap(rg -> rg.getReservation().getId(), ReservationGuest::getGuest, (a, b) -> a));
        return PageResponse.from(page, reservation -> reservationMapper.toFrontDeskSummary(reservation, primaryGuests.get(reservation.getId())));
    }

    @Override
    public ReservationDetailResponse findByReference(String bookingReference) {
        CustomUserDetails principal = requirePrincipal();
        Reservation reservation = findReservation(bookingReference);
        requireCanView(reservation, principal);
        return toDetailResponse(reservation);
    }

    @Override
    @Transactional
    public ReservationDetailResponse confirm(String bookingReference) {
        CustomUserDetails principal = requirePrincipal();
        requireOperationalStaff(principal);

        Reservation reservation = findReservationForUpdate(bookingReference);
        if (reservation.getStatus() != ReservationStatus.PENDING) {
            throw new ConflictException("Only pending reservations can be confirmed");
        }
        if (isExpired(reservation)) {
            throw new ConflictException("Pending reservation has expired");
        }

        applyTransition(
                reservation,
                ReservationStatus.CONFIRMED,
                requireUser(principal.getId()),
                "Reservation confirmed"
        );
        notifyCustomer(reservation, NotificationType.RESERVATION, "Reservation confirmed",
                "Reservation " + reservation.getBookingReference() + " is confirmed.");
        return toDetailResponse(reservation);
    }

    @Override
    @Transactional
    public ReservationDetailResponse cancel(String bookingReference) {
        CustomUserDetails principal = requirePrincipal();
        Reservation reservation = findReservationForUpdate(bookingReference);
        requireCanModify(reservation, principal);

        if (reservation.getStatus() != ReservationStatus.PENDING
                && reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new ConflictException("Reservation cannot be canceled in its current status");
        }

        applyTransition(
                reservation,
                ReservationStatus.CANCELED,
                requireUser(principal.getId()),
                "Reservation canceled"
        );
        notifyCustomer(reservation, NotificationType.RESERVATION, "Reservation canceled",
                "Reservation " + reservation.getBookingReference() + " was canceled.");
        return toDetailResponse(reservation);
    }

    @Override
    @Transactional
    public ReservationDetailResponse checkIn(String bookingReference) {
        CustomUserDetails principal = requirePrincipal();
        requireOperationalStaff(principal);

        Reservation reservation = findReservationForUpdate(bookingReference);
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new ConflictException("Only confirmed reservations can be checked in");
        }
        if (!LocalDate.now(ZoneOffset.UTC).equals(reservation.getCheckInDate())) {
            throw new BadRequestException("Check-in is only allowed on the check-in date");
        }

        long readyRooms = roomRepository.countByRoomTypeIdAndActiveTrueAndStatus(
                reservation.getRoomType().getId(),
                RoomStatus.READY
        );
        if (readyRooms < reservation.getRoomQuantity()) {
            throw new ConflictException("Rooms are not ready for check-in");
        }

        applyTransition(
                reservation,
                ReservationStatus.CHECKED_IN,
                requireUser(principal.getId()),
                "Guest checked in"
        );
        notifyCustomer(reservation, NotificationType.CHECK_IN, "Reservation checked in",
                "Reservation " + reservation.getBookingReference() + " is checked in.");
        return toDetailResponse(reservation);
    }

    @Override
    @Transactional
    public ReservationDetailResponse checkOut(String bookingReference) {
        CustomUserDetails principal = requirePrincipal();
        requireOperationalStaff(principal);

        Reservation reservation = findReservationForUpdate(bookingReference);
        if (reservation.getStatus() != ReservationStatus.CHECKED_IN) {
            throw new ConflictException("Only checked-in reservations can be checked out");
        }

        applyTransition(
                reservation,
                ReservationStatus.CHECKED_OUT,
                requireUser(principal.getId()),
                "Guest checked out"
        );
        notifyCustomer(reservation, NotificationType.CHECK_OUT, "Reservation checked out",
                "Reservation " + reservation.getBookingReference() + " is checked out.");
        return toDetailResponse(reservation);
    }

    @Override
    @Transactional
    public ReservationDetailResponse complete(String bookingReference) {
        CustomUserDetails principal = requirePrincipal();
        requireOperationalStaff(principal);

        Reservation reservation = findReservationForUpdate(bookingReference);
        if (reservation.getStatus() != ReservationStatus.CHECKED_OUT) {
            throw new ConflictException("Only checked-out reservations can be completed");
        }

        applyTransition(
                reservation,
                ReservationStatus.COMPLETED,
                requireUser(principal.getId()),
                "Reservation completed"
        );
        notifyCustomer(reservation, NotificationType.SYSTEM, "Reservation completed",
                "Reservation " + reservation.getBookingReference() + " is completed. Thank you for staying with us.");
        return toDetailResponse(reservation);
    }

    @Override
    @Transactional
    public void expirePendingReservations() {
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        List<Long> reservationIds = reservationRepository.findExpirableReservationIds(
                ReservationStatus.PENDING,
                now,
                PageRequest.of(0, operationsProperties.getExpiryBatchSize())
        );

        for (Long reservationId : reservationIds) {
            reservationRepository.findByIdForUpdate(reservationId).ifPresent(reservation -> {
                if (reservation.getStatus() != ReservationStatus.PENDING || !isExpired(reservation, now)) {
                    return;
                }
                applyTransition(
                        reservation,
                        ReservationStatus.EXPIRED,
                        null,
                        "Pending reservation expired"
                );
            });
        }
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
        bookingPolicyService.validateRoomCapacity(
                roomType.getMaxOccupancy(),
                request.getAdults(),
                request.getChildren(),
                request.getRoomQuantity()
        );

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
        reservation.setPendingExpiresAt(
                LocalDateTime.now(ZoneOffset.UTC).plusMinutes(operationsProperties.getHoldMinutes())
        );
        reservation.setCreatedBy(customer);

        Reservation saved = saveReservation(reservation, customer, idempotencyKey);
        savePrimaryGuest(saved, guestRequest);
        saveStatusHistory(saved, null, saved.getStatus(), customer, "Reservation created");
        notifyCustomer(saved, NotificationType.RESERVATION, "Reservation created",
                "Reservation " + saved.getBookingReference() + " was created.");
        return reservationMapper.toResponse(saved);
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

    private void notifyCustomer(Reservation reservation, NotificationType type, String title, String message) {
        if (reservation.getCustomer() == null || reservation.getCustomer().getId() == null) {
            return;
        }
        notificationService.notifyUser(
                reservation.getCustomer().getId(),
                type,
                title,
                message,
                "RESERVATION",
                reservation.getId()
        );
    }

    private void applyTransition(
            Reservation reservation,
            ReservationStatus newStatus,
            User changedBy,
            String reason
    ) {
        ReservationStatus previousStatus = reservation.getStatus();
        reservation.setStatus(newStatus);
        if (newStatus != ReservationStatus.PENDING) {
            reservation.setPendingExpiresAt(null);
        }
        saveStatusHistory(reservation, previousStatus, newStatus, changedBy, reason);
    }

    private void saveStatusHistory(
            Reservation reservation,
            ReservationStatus previousStatus,
            ReservationStatus newStatus,
            User changedBy,
            String reason
    ) {
        ReservationStatusHistory history = new ReservationStatusHistory();
        history.setReservation(reservation);
        history.setPreviousStatus(previousStatus);
        history.setNewStatus(newStatus);
        history.setChangedBy(changedBy);
        history.setReason(reason);
        reservationStatusHistoryRepository.save(history);
    }

    private ReservationDetailResponse toDetailResponse(Reservation reservation) {
        ReservationGuestResponse guest = reservationGuestRepository
                .findPrimaryByReservationId(reservation.getId())
                .map(link -> reservationMapper.toGuestResponse(link.getGuest()))
                .orElse(null);
        List<ReservationStatusHistory> history =
                reservationStatusHistoryRepository.findByReservationIdOrderByCreatedAtAsc(reservation.getId());
        return reservationMapper.toDetailResponse(reservation, guest, history);
    }

    private Reservation findReservation(String bookingReference) {
        return reservationRepository.findByBookingReference(bookingReference)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
    }

    private Reservation findReservationForUpdate(String bookingReference) {
        return reservationRepository.findByBookingReferenceForUpdate(bookingReference)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
    }

    private User requireUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));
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

    private boolean isOperationalStaff(CustomUserDetails principal) {
        return isAdmin(principal) || isStaffWithDuty(principal, StaffDuty.FRONT_DESK);
    }

    private void requireOperationalStaff(CustomUserDetails principal) {
        if (!isOperationalStaff(principal)) {
            throw new ForbiddenException("Staff or admin access required");
        }
    }

    private void requireCanView(Reservation reservation, CustomUserDetails principal) {
        if (isOperationalStaff(principal)
                || isStaffWithDuty(principal, StaffDuty.HOUSEKEEPING)
                || isOwner(reservation, principal)) {
            return;
        }
        throw new ForbiddenException("You cannot access this reservation");
    }

    private void requireCanModify(Reservation reservation, CustomUserDetails principal) {
        if (isOperationalStaff(principal) || isOwner(reservation, principal)) {
            return;
        }
        throw new ForbiddenException("You cannot modify this reservation");
    }

    private Specification<Reservation> buildFrontDeskSearchSpecification(FrontDeskReservationSearchRequest request) {
        return (root, query, cb) -> {
            query.distinct(true);
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(request.getBookingReference())) {
                predicates.add(cb.like(cb.lower(root.get("bookingReference")), "%" + request.getBookingReference().trim().toLowerCase(Locale.ROOT) + "%"));
            }
            if (request.getStatus() != null) {
                predicates.add(cb.equal(root.get("status"), request.getStatus()));
            }
            if (request.getCheckInDate() != null) {
                predicates.add(cb.equal(root.get("checkInDate"), request.getCheckInDate()));
            }
            if (request.getCheckOutDate() != null) {
                predicates.add(cb.equal(root.get("checkOutDate"), request.getCheckOutDate()));
            }
            boolean needGuestJoin = StringUtils.hasText(request.getGuestName()) || StringUtils.hasText(request.getContact());
            if (needGuestJoin) {
                Join<Object, Object> reservationGuest = root.join("reservationGuests", JoinType.LEFT);
                Join<Object, Object> guest = reservationGuest.join("guest", JoinType.LEFT);
                predicates.add(cb.isTrue(reservationGuest.get("isPrimary")));
                if (StringUtils.hasText(request.getGuestName())) {
                    predicates.add(cb.like(cb.lower(guest.get("fullName")), "%" + request.getGuestName().trim().toLowerCase(Locale.ROOT) + "%"));
                }
                if (StringUtils.hasText(request.getContact())) {
                    String like = "%" + request.getContact().trim().toLowerCase(Locale.ROOT) + "%";
                    predicates.add(cb.or(
                            cb.like(cb.lower(guest.get("email")), like),
                            cb.like(cb.lower(guest.get("phone")), like)
                    ));
                }
            }
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
    }

    private boolean isOwner(Reservation reservation, CustomUserDetails principal) {
        return principal.getRole() == UserRole.CUSTOMER
                && reservation.getCustomer().getId().equals(principal.getId());
    }

    private boolean isExpired(Reservation reservation) {
        return isExpired(reservation, LocalDateTime.now(ZoneOffset.UTC));
    }

    private boolean isExpired(Reservation reservation, LocalDateTime now) {
        return reservation.getPendingExpiresAt() != null
                && !reservation.getPendingExpiresAt().isAfter(now);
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
