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
import com.hotel.hotel_reservation_system.enums.ReservationLifecycle;
import com.hotel.hotel_reservation_system.enums.ReservationSource;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.RoomStatus;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ForbiddenException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.mapper.ReservationMapper;
import com.hotel.hotel_reservation_system.mapper.RoomMapper;
import com.hotel.hotel_reservation_system.model.Guest;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.ReservationGuest;
import com.hotel.hotel_reservation_system.model.ReservationGuestId;
import com.hotel.hotel_reservation_system.model.ReservationStatusHistory;
import com.hotel.hotel_reservation_system.model.Room;
import com.hotel.hotel_reservation_system.model.RoomStatusHistory;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.model.Stay;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.GuestRepository;
import com.hotel.hotel_reservation_system.repository.ReservationGuestRepository;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.ReservationStatusHistoryRepository;
import com.hotel.hotel_reservation_system.repository.RoomRepository;
import com.hotel.hotel_reservation_system.repository.RoomStatusHistoryRepository;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
import com.hotel.hotel_reservation_system.repository.StayRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CurrentUserProvider;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.service.AuditService;
import com.hotel.hotel_reservation_system.service.AvailabilityService;
import com.hotel.hotel_reservation_system.service.BookingPolicyService;
import com.hotel.hotel_reservation_system.service.CleaningTaskService;
import com.hotel.hotel_reservation_system.service.PaymentLedgerService;
import com.hotel.hotel_reservation_system.service.ReservationPricingService;
import com.hotel.hotel_reservation_system.service.NotificationService;
import com.hotel.hotel_reservation_system.service.ReservationService;
import com.hotel.hotel_reservation_system.dto.request.reservation.AssignRoomRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.AvailableRoomRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.CheckInRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.CheckOutRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.FrontDeskArrivalDepartureRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.ReservationBalanceResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskCheckInResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskCheckOutResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskReservationSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskStayResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomResponse;
import org.springframework.data.domain.Page;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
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
import java.util.Map;
import java.util.stream.Collectors;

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
    private final RoomMapper roomMapper;
    private final StayRepository stayRepository;
    private final RoomStatusHistoryRepository roomStatusHistoryRepository;
    private final PaymentLedgerService paymentLedgerService;
    private final PasswordEncoder passwordEncoder;
    private final CleaningTaskService cleaningTaskService;
    private final AuditService auditService;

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

        return createReservation(
                request,
                principal.getId(),
                guestRequest,
                request.getIdempotencyKey(),
                requireUser(principal.getId()),
                ReservationSource.WEBSITE
        );
    }

    @Override
    @Transactional
    public ReservationResponse createForStaff(CreateReservationRequest request) {
        CustomUserDetails principal = requirePrincipal();
        requireOperationalStaff(principal);

        bookingPolicyService.validateStayDates(request.getCheckInDate(), request.getCheckOutDate());
        bookingPolicyService.validateGuestCounts(request.getAdults(), request.getChildren());
        bookingPolicyService.validateRoomQuantity(request.getRoomQuantity());

        ReservationGuestRequest guestRequest = request.getGuest();
        if (guestRequest == null) {
            throw new BadRequestException("Guest details are required");
        }
        validateGuestRequest(guestRequest);

        User staff = requireUser(principal.getId());
        User customer = resolveStaffAssistedCustomer(guestRequest);
        return createReservation(
                request,
                customer.getId(),
                guestRequest,
                request.getIdempotencyKey(),
                staff,
                ReservationSource.FRONT_DESK
        );
    }

    private User resolveStaffAssistedCustomer(ReservationGuestRequest guestRequest) {
        String email = guestRequest.getEmail().trim();
        Optional<User> existing = userRepository.findByEmailIgnoreCase(email);
        if (existing.isPresent()) {
            User user = existing.get();
            if (user.getRole() != UserRole.CUSTOMER) {
                throw new ConflictException("Booking email belongs to a staff or admin account");
            }
            if (!user.isActive()) {
                throw new ConflictException("Customer account is inactive");
            }
            return user;
        }
        User user = new User();
        user.setEmail(email);
        user.setFullName(guestRequest.getFullName().trim());
        user.setPhone(guestRequest.getPhone().trim());
        user.setPasswordHash(passwordEncoder.encode(UUID.randomUUID().toString()));
        user.setRole(UserRole.CUSTOMER);
        user.setActive(true);
        user.setEmailVerified(false);
        user.setTelegramNotificationsEnabled(false);
        return userRepository.saveAndFlush(user);
    }

    @Override
    public PageResponse<FrontDeskReservationSummaryResponse> getExpectedArrivals(FrontDeskArrivalDepartureRequest request) {
        CustomUserDetails principal = requirePrincipal();
        requireOperationalStaff(principal);
        LocalDate date = request.getDate() == null ? LocalDate.now(ZoneOffset.UTC) : request.getDate();
        Page<Reservation> page = reservationRepository.findByStatusAndCheckInDateOrderByCreatedAtAsc(ReservationStatus.CONFIRMED, date, request.toPageable());
        return toFrontDeskSummaryPage(page);
    }

    @Override
    public PageResponse<FrontDeskReservationSummaryResponse> getEligibleCheckIns(FrontDeskArrivalDepartureRequest request) {
        CustomUserDetails principal = requirePrincipal();
        requireOperationalStaff(principal);
        LocalDate date = request.getDate() == null ? LocalDate.now(ZoneOffset.UTC) : request.getDate();
        Page<Reservation> page = reservationRepository.findByStatusAndCheckInDateOrderByCreatedAtAsc(ReservationStatus.CONFIRMED, date, request.toPageable());
        return toFrontDeskSummaryPage(page);
    }

    @Override
    public PageResponse<FrontDeskReservationSummaryResponse> getActiveStays(FrontDeskArrivalDepartureRequest request) {
        CustomUserDetails principal = requirePrincipal();
        requireOperationalStaff(principal);
        Page<Reservation> page = reservationRepository.findByStatusOrderByUpdatedAtDesc(ReservationStatus.CHECKED_IN, request.toPageable());
        return toFrontDeskSummaryPage(page);
    }

    @Override
    public PageResponse<FrontDeskReservationSummaryResponse> getExpectedDepartures(FrontDeskArrivalDepartureRequest request) {
        CustomUserDetails principal = requirePrincipal();
        requireOperationalStaff(principal);
        LocalDate date = request.getDate() == null ? LocalDate.now(ZoneOffset.UTC) : request.getDate();
        Page<Reservation> page = reservationRepository.findByStatusAndCheckOutDateOrderByCreatedAtAsc(ReservationStatus.CHECKED_IN, date, request.toPageable());
        return toFrontDeskSummaryPage(page);
    }

    private PageResponse<FrontDeskReservationSummaryResponse> toFrontDeskSummaryPage(Page<Reservation> page) {
        List<Long> ids = page.getContent().stream().map(Reservation::getId).toList();
        Map<Long, Guest> primaryGuests = ids.isEmpty()
                ? Map.of()
                : reservationGuestRepository.findPrimaryByReservationIds(ids).stream()
                .collect(Collectors.toMap(rg -> rg.getReservation().getId(), ReservationGuest::getGuest, (a, b) -> a));
        Map<Long, String> assignedRooms = ids.isEmpty()
                ? Map.of()
                : stayRepository.findActiveByReservationIds(ids).stream()
                .collect(Collectors.toMap(
                        stay -> stay.getReservation().getId(),
                        stay -> stay.getRoom().getRoomNumber(),
                        (a, b) -> a
                ));
        return PageResponse.from(page, reservation -> reservationMapper.toFrontDeskSummary(
                reservation,
                primaryGuests.get(reservation.getId()),
                assignedRooms.get(reservation.getId())
        ));
    }

    @Override
    public PageResponse<RoomResponse> getAssignableRooms(AvailableRoomRequest request) {
        requireOperationalStaff(requirePrincipal());
        String roomNumber = StringUtils.hasText(request.getRoomNumber()) ? request.getRoomNumber().trim() : null;
        Page<Room> page = roomRepository.findAssignableRooms(
                RoomStatus.READY,
                request.getRoomTypeId(),
                roomNumber,
                request.getFloorNumber(),
                request.toPageable()
        );
        return PageResponse.from(page, roomMapper::toRoomResponse);
    }

    @Override
    @Transactional
    public FrontDeskStayResponse assignRoom(String bookingReference, AssignRoomRequest request) {
        requireOperationalStaff(requirePrincipal());
        if (request.getRoomId() == null) {
            throw new BadRequestException("roomId is required");
        }

        Reservation reservation = findReservationForUpdate(bookingReference);
        requireAssignableReservation(reservation);
        User actor = requireUser(requirePrincipal().getId());
        Stay stay = assignRoom(reservation, request.getRoomId(), request.getNotes(), actor);
        return toStayResponse(stay);
    }

    @Override
    @Transactional(readOnly = true)
    public FrontDeskStayResponse getStay(String bookingReference) {
        requireOperationalStaff(requirePrincipal());
        Reservation reservation = findReservation(bookingReference);
        Stay stay = stayRepository.findByReservationId(reservation.getId())
                .orElseThrow(() -> new ResourceNotFoundException("No room assigned to this reservation"));
        return toStayResponse(stay);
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
        releaseStayIfNotCheckedIn(reservation);
        notifyCustomer(reservation, NotificationType.RESERVATION, "Reservation canceled",
                "Reservation " + reservation.getBookingReference() + " was canceled.");
        return toDetailResponse(reservation);
    }

    @Override
    @Transactional
    public ReservationDetailResponse checkIn(String bookingReference) {
        return checkIn(bookingReference, null).getReservation();
    }

    @Override
    @Transactional
    public FrontDeskCheckInResponse checkIn(String bookingReference, CheckInRequest request) {
        CustomUserDetails principal = requirePrincipal();
        requireOperationalStaff(principal);

        Reservation reservation = findReservationForUpdate(bookingReference);
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new ConflictException("Only confirmed reservations can be checked in");
        }
        if (!LocalDate.now(ZoneOffset.UTC).equals(reservation.getCheckInDate())) {
            throw new BadRequestException("Check-in is only allowed on the check-in date");
        }
        requireAssignableReservation(reservation);

        User actor = requireUser(principal.getId());
        CheckInRequest payload = request == null ? new CheckInRequest() : request;
        Stay stay;
        if (payload.getRoomId() != null) {
            stay = assignRoom(reservation, payload.getRoomId(), payload.getNotes(), actor);
        } else {
            stay = findOrAssignRoomForCheckIn(reservation, payload.getNotes(), actor);
        }
        Room room = lockAssignableRoom(stay.getRoom().getId(), reservation);
        stay.setRoom(room);
        if (StringUtils.hasText(payload.getNotes())) {
            stay.setNotes(payload.getNotes().trim());
        }
        stay.setActualCheckIn(LocalDateTime.now(ZoneOffset.UTC));
        stay.setCheckedInBy(actor);
        stayRepository.saveAndFlush(stay);

        RoomStatus previousRoomStatus = room.getStatus();
        room.setStatus(RoomStatus.OCCUPIED);
        saveRoomStatusHistory(room, previousRoomStatus, RoomStatus.OCCUPIED, actor,
                "Guest checked in for reservation " + reservation.getBookingReference());

        applyTransition(
                reservation,
                ReservationStatus.CHECKED_IN,
                actor,
                "Guest checked in"
        );
        notifyCustomer(reservation, NotificationType.CHECK_IN, "Reservation checked in",
                "Reservation " + reservation.getBookingReference() + " is checked in.");
        return FrontDeskCheckInResponse.builder()
                .reservation(toDetailResponse(reservation))
                .stay(toStayResponse(stay))
                .build();
    }

    @Override
    @Transactional
    public ReservationDetailResponse checkOut(String bookingReference) {
        return checkOut(bookingReference, null).getReservation();
    }

    @Override
    @Transactional
    public FrontDeskCheckOutResponse checkOut(String bookingReference, CheckOutRequest request) {
        CustomUserDetails principal = requirePrincipal();
        requireOperationalStaff(principal);

        Reservation reservation = findReservationForUpdate(bookingReference);
        if (reservation.getStatus() != ReservationStatus.CHECKED_IN) {
            throw new ConflictException("Only checked-in reservations can be checked out");
        }
        Stay stay = stayRepository.findByReservationIdForUpdate(reservation.getId())
                .orElseThrow(() -> new ConflictException("No active stay found for this reservation"));
        if (stay.getActualCheckOut() != null) {
            throw new ConflictException("This stay has already been checked out");
        }

        ReservationBalanceResponse balance = paymentLedgerService.getBalance(reservation);
        if (!balance.isFullyPaid()) {
            throw new ConflictException("Outstanding balance of "
                    + balance.getOutstandingBalance() + " " + balance.getCurrency()
                    + " must be settled before check-out");
        }

        User actor = requireUser(principal.getId());
        Room room = stay.getRoom();
        if (room.getStatus() != RoomStatus.OCCUPIED) {
            throw new ConflictException("Assigned room must be OCCUPIED before check-out");
        }
        room.setStatus(RoomStatus.DIRTY);
        saveRoomStatusHistory(room, RoomStatus.OCCUPIED, RoomStatus.DIRTY, actor,
                "Guest checked out from reservation " + reservation.getBookingReference());
        cleaningTaskService.ensureTaskForDirtyRoom(room, actor);

        stay.setActualCheckOut(LocalDateTime.now(ZoneOffset.UTC));
        stay.setCheckedOutBy(actor);
        if (request != null && StringUtils.hasText(request.getNotes())) {
            stay.setNotes(request.getNotes().trim());
        }
        stayRepository.saveAndFlush(stay);

        applyTransition(
                reservation,
                ReservationStatus.CHECKED_OUT,
                actor,
                "Guest checked out"
        );
        notifyCustomer(reservation, NotificationType.CHECK_OUT, "Reservation checked out",
                "Reservation " + reservation.getBookingReference() + " is checked out.");
        return FrontDeskCheckOutResponse.builder()
                .reservation(toDetailResponse(reservation))
                .stay(toStayResponse(stay))
                .balance(balance)
                .build();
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
            String idempotencyKey,
            User createdBy,
            ReservationSource source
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
        reservation.setSource(source);
        reservation.setBookingReference(generateBookingReference());
        reservation.setPendingExpiresAt(
                LocalDateTime.now(ZoneOffset.UTC).plusMinutes(operationsProperties.getHoldMinutes())
        );
        reservation.setCreatedBy(createdBy);

        Reservation saved = saveReservation(reservation, customer, idempotencyKey);
        savePrimaryGuest(saved, guestRequest);
        saveStatusHistory(saved, null, saved.getStatus(), createdBy, "Reservation created");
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

    private void releaseStayIfNotCheckedIn(Reservation reservation) {
        stayRepository.findByReservationId(reservation.getId())
                .filter(stay -> stay.getActualCheckIn() == null)
                .ifPresent(stayRepository::delete);
    }

    private void applyTransition(
            Reservation reservation,
            ReservationStatus newStatus,
            User changedBy,
            String reason
    ) {
        ReservationStatus previousStatus = reservation.getStatus();
        ReservationLifecycle.assertTransition(previousStatus, newStatus);
        reservation.setStatus(newStatus);
        if (newStatus != ReservationStatus.PENDING) {
            reservation.setPendingExpiresAt(null);
        }
        saveStatusHistory(reservation, previousStatus, newStatus, changedBy, reason);
        auditService.record(
                changedBy,
                "RESERVATION_STATUS_CHANGED",
                "Reservation",
                reservation.getId(),
                Map.of("status", previousStatus.name()),
                Map.of("status", newStatus.name()),
                "Reservation status changed" + (reason != null && !reason.isBlank() ? ": " + reason : ""));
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

    private void requireAssignableReservation(Reservation reservation) {
        if (reservation.getStatus() != ReservationStatus.CONFIRMED) {
            throw new ConflictException("Only confirmed reservations can be assigned a room");
        }
        if (reservation.getRoomQuantity() == null || reservation.getRoomQuantity() != 1) {
            throw new ConflictException("Physical room assignment currently supports one room per reservation");
        }
    }

    private Stay assignRoom(Reservation reservation, Long roomId, String notes, User actor) {
        Room room = lockAssignableRoom(roomId, reservation);
        Stay stay = stayRepository.findByReservationId(reservation.getId()).orElse(null);
        if (stay != null && stay.getActualCheckIn() != null) {
            throw new ConflictException("Reservation has already been checked in");
        }
        if (stay == null) {
            stay = new Stay();
            stay.setReservation(reservation);
        } else if (stay.getRoom() != null && !stay.getRoom().getId().equals(room.getId())) {
            throw new ConflictException("Reservation already has a different room assigned");
        }
        stay.setRoom(room);
        if (stay.getAssignedAt() == null) {
            stay.setAssignedBy(actor);
            stay.setAssignedAt(LocalDateTime.now(ZoneOffset.UTC));
        }
        if (StringUtils.hasText(notes)) {
            stay.setNotes(notes.trim());
        }
        return stayRepository.saveAndFlush(stay);
    }

    private Stay findOrAssignRoomForCheckIn(Reservation reservation, String notes, User actor) {
        Optional<Stay> existing = stayRepository.findByReservationId(reservation.getId());
        if (existing.isPresent()) {
            return assignRoom(reservation, existing.get().getRoom().getId(), notes, actor);
        }
        Room room = roomRepository.findAssignableRoomsForStay(
                RoomStatus.READY,
                reservation.getRoomType().getId(),
                reservation.getCheckInDate(),
                reservation.getCheckOutDate(),
                PageRequest.of(0, 1, Sort.by(Sort.Direction.ASC, "roomNumber"))
        ).getContent().stream().findFirst()
                .orElseThrow(() -> new ConflictException("Rooms are not ready for check-in"));
        return assignRoom(reservation, room.getId(), notes, actor);
    }

    private Room lockAssignableRoom(Long roomId, Reservation reservation) {
        Room room = roomRepository.findByIdForUpdate(roomId)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found with id: " + roomId));
        if (!room.isActive()) {
            throw new ConflictException("Room is not active");
        }
        if (room.getStatus() != RoomStatus.READY) {
            throw new ConflictException("Room must be READY before it can be assigned for check-in");
        }
        if (!room.getRoomType().getId().equals(reservation.getRoomType().getId())) {
            throw new BadRequestException("Selected room does not match the reserved room type");
        }
        if (stayRepository.existsOverlappingActiveStay(
                roomId, reservation.getId(),
                reservation.getCheckInDate(), reservation.getCheckOutDate())) {
            throw new ConflictException("Room is already assigned to an active stay");
        }
        return room;
    }

    private void saveRoomStatusHistory(
            Room room,
            RoomStatus previousStatus,
            RoomStatus newStatus,
            User changedBy,
            String reason
    ) {
        RoomStatusHistory history = new RoomStatusHistory();
        history.setRoom(room);
        history.setPreviousStatus(previousStatus);
        history.setNewStatus(newStatus);
        history.setChangedBy(changedBy);
        history.setReason(reason);
        roomStatusHistoryRepository.save(history);
    }

    private FrontDeskStayResponse toStayResponse(Stay stay) {
        return FrontDeskStayResponse.builder()
                .stayId(stay.getId())
                .bookingReference(stay.getReservation().getBookingReference())
                .room(roomMapper.toRoomResponse(stay.getRoom()))
                .actualCheckIn(stay.getActualCheckIn())
                .actualCheckOut(stay.getActualCheckOut())
                .checkedInById(stay.getCheckedInBy() == null ? null : stay.getCheckedInBy().getId())
                .checkedOutById(stay.getCheckedOutBy() == null ? null : stay.getCheckedOutBy().getId())
                .assignedById(stay.getAssignedBy() == null ? null : stay.getAssignedBy().getId())
                .assignedAt(stay.getAssignedAt())
                .notes(stay.getNotes())
                .build();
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
