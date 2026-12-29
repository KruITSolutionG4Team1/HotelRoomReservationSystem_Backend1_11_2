package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.request.reservation.CancelReservationRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationGuestRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.UpdateReservationRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.BookingCancellationResultResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.BookingModificationResultResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.MyReservationDetailResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.MyReservationSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.PriceBreakdownResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationGuestResponse;
import com.hotel.hotel_reservation_system.enums.NotificationType;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.enums.ReservationLifecycle;
import com.hotel.hotel_reservation_system.repository.StayRepository;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.mapper.ReservationMapper;
import com.hotel.hotel_reservation_system.model.Guest;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.ReservationGuest;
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
import com.hotel.hotel_reservation_system.service.AvailabilityService;
import com.hotel.hotel_reservation_system.service.BookingPolicyService;
import com.hotel.hotel_reservation_system.service.CustomerReservationService;
import com.hotel.hotel_reservation_system.service.NotificationService;
import com.hotel.hotel_reservation_system.service.ReservationCancellationPolicy;
import com.hotel.hotel_reservation_system.service.ReservationModificationPolicy;
import com.hotel.hotel_reservation_system.service.ReservationPricingService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class CustomerReservationServiceImpl implements CustomerReservationService {

    private final ReservationRepository reservationRepository;
    private final ReservationStatusHistoryRepository reservationStatusHistoryRepository;
    private final ReservationGuestRepository reservationGuestRepository;
    private final GuestRepository guestRepository;
    private final PaymentRepository paymentRepository;
    private final RoomRepository roomRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final UserRepository userRepository;
    private final CurrentUserProvider currentUserProvider;
    private final BookingPolicyService bookingPolicyService;
    private final ReservationPricingService reservationPricingService;
    private final ReservationModificationPolicy modificationPolicy;
    private final ReservationCancellationPolicy cancellationPolicy;
    private final NotificationService notificationService;
    private final ReservationMapper reservationMapper;
    private final AvailabilityService availabilityService;
    private final StayRepository stayRepository;

    @Override
    public PageResponse<MyReservationSummaryResponse> getMyReservations(ReservationStatus status, Pageable pageable) {
        Long customerId = currentUserId();
        Page<Reservation> page = status == null
                ? reservationRepository.findByCustomerIdOrderByCreatedAtDesc(customerId, pageable)
                : reservationRepository.findByCustomerIdAndStatusOrderByCreatedAtDesc(customerId, status, pageable);
        return PageResponse.from(page, reservationMapper::toMySummary);
    }

    @Override
    public MyReservationDetailResponse getMyReservation(String bookingReference) {
        Reservation reservation = reservationRepository.findByBookingReferenceAndCustomerId(bookingReference, currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
        return toMyDetail(reservation);
    }

    @Override
    public BookingModificationResultResponse previewModification(String bookingReference, UpdateReservationRequest request) {
        Reservation reservation = reservationRepository.findByBookingReferenceAndCustomerId(bookingReference, currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
        validateModificationRequest(reservation, request);

        RoomType targetRoomType = resolveTargetRoomType(reservation, request);
        validateAvailabilityForModification(reservation, targetRoomType, request);
        PriceBreakdownResponse previousPrice = reservationMapper.toPriceBreakdown(reservation);
        PriceBreakdownResponse newPrice = calculatePrice(targetRoomType, request);

        return BookingModificationResultResponse.builder()
                .bookingReference(reservation.getBookingReference())
                .eligible(true)
                .applied(false)
                .message("Modification is eligible. Confirm to apply changes.")
                .previousPrice(previousPrice)
                .newPrice(newPrice)
                .reservation(toMyDetail(reservation))
                .build();
    }

    @Override
    @Transactional
    public BookingModificationResultResponse modifyReservation(String bookingReference, UpdateReservationRequest request) {
        Long customerId = currentUserId();
        Reservation reservation = reservationRepository.findByBookingReferenceAndCustomerIdForUpdate(bookingReference, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
        validateModificationRequest(reservation, request);

        RoomType targetRoomType = resolveTargetRoomTypeForUpdate(reservation, request);
        validateAvailabilityForModification(reservation, targetRoomType, request);

        PriceBreakdownResponse previousPrice = reservationMapper.toPriceBreakdown(reservation);
        PriceBreakdownResponse newPrice = calculatePrice(targetRoomType, request);

        reservation.setRoomType(targetRoomType);
        reservation.setCheckInDate(request.getCheckInDate());
        reservation.setCheckOutDate(request.getCheckOutDate());
        reservation.setAdults(request.getAdults());
        reservation.setChildren(request.getChildren());
        reservation.setGuestCount(request.getAdults() + request.getChildren());
        reservation.setRoomQuantity(request.getRoomQuantity());
        reservation.setSpecialRequests(request.getSpecialRequests());
        reservationMapper.applyPrice(reservation, newPrice);
        applyGuestUpdate(reservation, request.getGuest());

        Reservation saved = reservationRepository.save(reservation);
        releaseStayIfAssignmentInvalid(saved, targetRoomType, request.getRoomQuantity());
        saveStatusHistory(saved, saved.getStatus(), saved.getStatus(), getCurrentUser(customerId),
                normalizeReason(request.getReason(), "Reservation modified by customer"));
        notifyCustomer(customerId, NotificationType.RESERVATION, "Reservation modified",
                "Reservation " + saved.getBookingReference() + " was modified.", "RESERVATION", saved.getId());

        return BookingModificationResultResponse.builder()
                .bookingReference(saved.getBookingReference())
                .eligible(true)
                .applied(true)
                .message("Reservation updated successfully.")
                .previousPrice(previousPrice)
                .newPrice(newPrice)
                .reservation(toMyDetail(saved))
                .build();
    }

    @Override
    @Transactional
    public BookingCancellationResultResponse cancelMyReservation(String bookingReference, CancelReservationRequest request) {
        Long customerId = currentUserId();
        Reservation reservation = reservationRepository.findByBookingReferenceAndCustomerIdForUpdate(bookingReference, customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));

        ReservationCancellationPolicy.CancellationDecision decision = cancellationPolicy.evaluate(reservation);
        if (!decision.eligible()) {
            throw new ConflictException(decision.reason());
        }

        ReservationStatus fromStatus = reservation.getStatus();
        ReservationLifecycle.assertTransition(fromStatus, ReservationStatus.CANCELED);
        String reason = normalizeReason(request == null ? null : request.getReason(), "Canceled by customer");
        reservation.setStatus(ReservationStatus.CANCELED);
        reservation.setCanceledBy(getCurrentUser(customerId));
        reservation.setCancellationReason(reason);
        Reservation saved = reservationRepository.save(reservation);
        releaseStayIfNotCheckedIn(saved);
        saveStatusHistory(saved, fromStatus, ReservationStatus.CANCELED, getCurrentUser(customerId), reason);
        notifyCustomer(customerId, NotificationType.RESERVATION, "Reservation canceled",
                "Reservation " + saved.getBookingReference() + " was canceled.", "RESERVATION", saved.getId());

        return BookingCancellationResultResponse.builder()
                .bookingReference(saved.getBookingReference())
                .applied(true)
                .status(saved.getStatus())
                .cancellationReason(reason)
                .message("Reservation canceled successfully.")
                .feePercent(decision.feePercent())
                .feeAmount(decision.feeAmount())
                .refundEligible(decision.refundEligible())
                .refundNote(refundNote(decision))
                .reservation(toMyDetail(saved))
                .build();
    }

    private void validateModificationRequest(Reservation reservation, UpdateReservationRequest request) {
        String reason = modificationPolicy.ineligibleReason(reservation, request);
        if (reason != null) {
            throw new ConflictException(reason);
        }
        bookingPolicyService.validateStayDates(request.getCheckInDate(), request.getCheckOutDate());
        bookingPolicyService.validateGuestCounts(request.getAdults(), request.getChildren());
        bookingPolicyService.validateRoomQuantity(request.getRoomQuantity());
    }

    private RoomType resolveTargetRoomType(Reservation reservation, UpdateReservationRequest request) {
        Long targetRoomTypeId = request.getRoomTypeId() == null
                ? reservation.getRoomType().getId()
                : request.getRoomTypeId();
        RoomType roomType = roomTypeRepository.findById(targetRoomTypeId)
                .orElseThrow(() -> new ResourceNotFoundException("Room type not found"));
        validateTargetRoomType(roomType, request.getAdults(), request.getChildren(), request.getRoomQuantity());
        return roomType;
    }

    private RoomType resolveTargetRoomTypeForUpdate(Reservation reservation, UpdateReservationRequest request) {
        Long targetRoomTypeId = request.getRoomTypeId() == null
                ? reservation.getRoomType().getId()
                : request.getRoomTypeId();
        RoomType roomType = roomTypeRepository.findByIdForUpdate(targetRoomTypeId)
                .orElseThrow(() -> new ResourceNotFoundException("Room type not found"));
        validateTargetRoomType(roomType, request.getAdults(), request.getChildren(), request.getRoomQuantity());
        return roomType;
    }

    private void validateTargetRoomType(RoomType roomType, Integer adults, Integer children, Integer roomQuantity) {
        if (!roomType.isActive()) {
            throw new BadRequestException("Room type is not active");
        }
        bookingPolicyService.validateRoomCapacity(roomType.getMaxOccupancy(), adults, children, roomQuantity);
    }

    private PriceBreakdownResponse calculatePrice(RoomType roomType, UpdateReservationRequest request) {
        return reservationPricingService.calculatePrice(
                roomType.getId(),
                request.getCheckInDate(),
                request.getCheckOutDate(),
                request.getRoomQuantity()
        );
    }

    private void validateAvailabilityForModification(Reservation reservation, RoomType roomType, UpdateReservationRequest request) {
        long availableRooms = availabilityService.getAvailability(
                roomType.getId(),
                request.getCheckInDate(),
                request.getCheckOutDate(),
                reservation.getId()
        ).getAvailableRooms();
        if (availableRooms < request.getRoomQuantity()) {
            throw new ConflictException("Not enough rooms available for the selected dates");
        }
    }

    private void applyGuestUpdate(Reservation reservation, ReservationGuestRequest request) {
        if (request == null) {
            return;
        }
        validateGuestRequest(request);
        ReservationGuest reservationGuest = reservationGuestRepository.findPrimaryByReservationId(reservation.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Primary guest not found"));
        Guest guest = reservationGuest.getGuest();
        guest.setFullName(request.getFullName().trim());
        guest.setEmail(request.getEmail().trim());
        guest.setPhone(request.getPhone().trim());
        guestRepository.save(guest);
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

    private MyReservationDetailResponse toMyDetail(Reservation reservation) {
        List<ReservationStatusHistory> history = reservationStatusHistoryRepository
                .findByReservationIdOrderByCreatedAtAsc(reservation.getId());
        List<Payment> payments = paymentRepository.findByReservationIdOrderByCreatedAtDesc(reservation.getId());
        Payment latestPayment = payments.stream()
                .filter(payment -> payment.getPaymentStatus() == PaymentStatus.SUCCESSFUL)
                .findFirst()
                .orElseGet(() -> payments.stream().findFirst().orElse(null));
        ReservationGuestResponse guest = reservationGuestRepository.findPrimaryByReservationId(reservation.getId())
                .map(link -> reservationMapper.toGuestResponse(link.getGuest()))
                .orElse(null);
        return reservationMapper.toMyDetail(reservation, reservationMapper.toPaymentSummary(latestPayment), guest, history);
    }

    private void releaseStayIfAssignmentInvalid(Reservation reservation, RoomType targetRoomType, Integer roomQuantity) {
        stayRepository.findByReservationId(reservation.getId())
                .filter(stay -> stay.getActualCheckIn() == null)
                .filter(stay -> !targetRoomType.getId().equals(stay.getRoom().getRoomType().getId())
                        || roomQuantity == null
                        || roomQuantity != 1)
                .ifPresent(stayRepository::delete);
    }

    private void releaseStayIfNotCheckedIn(Reservation reservation) {
        stayRepository.findByReservationId(reservation.getId())
                .filter(stay -> stay.getActualCheckIn() == null)
                .ifPresent(stayRepository::delete);
    }

    private void saveStatusHistory(Reservation reservation, ReservationStatus from, ReservationStatus to, User actor, String reason) {
        ReservationStatusHistory history = new ReservationStatusHistory();
        history.setReservation(reservation);
        history.setPreviousStatus(from);
        history.setNewStatus(to);
        history.setChangedBy(actor);
        history.setReason(reason);
        reservationStatusHistoryRepository.save(history);
    }

    private void notifyCustomer(Long userId, NotificationType type, String title, String message, String entityType, Long entityId) {
        notificationService.notifyUser(userId, type, title, message, entityType, entityId);
    }

    private String refundNote(ReservationCancellationPolicy.CancellationDecision decision) {
        if (!decision.refundEligible()) {
            return "No automatic refund is available for this reservation.";
        }
        return "Refund is eligible and must be processed by the payment workflow (BE-06); no refund was issued here.";
    }

    private String normalizeReason(String reason, String fallback) {
        if (reason == null || reason.isBlank()) {
            return fallback;
        }
        return reason.trim();
    }

    private Long currentUserId() {
        return currentUserProvider.requirePrincipal().getId();
    }

    private User getCurrentUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
