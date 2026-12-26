package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.config.PaymentProperties;
import com.hotel.hotel_reservation_system.dto.request.refund.CreateRefundRequest;
import com.hotel.hotel_reservation_system.dto.request.refund.RefundDecisionRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.refund.RefundResponse;
import com.hotel.hotel_reservation_system.enums.NotificationType;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.enums.RefundStatus;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.mapper.RefundMapper;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.model.Refund;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.PaymentRepository;
import com.hotel.hotel_reservation_system.repository.RefundRepository;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.service.AuditService;
import com.hotel.hotel_reservation_system.service.NotificationService;
import com.hotel.hotel_reservation_system.service.PaymentAccessService;
import com.hotel.hotel_reservation_system.service.PaymentLedgerService;
import com.hotel.hotel_reservation_system.service.RefundService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.Year;
import java.time.ZoneOffset;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RefundServiceImpl implements RefundService {

    private final RefundRepository refundRepository;
    private final PaymentRepository paymentRepository;
    private final ReservationRepository reservationRepository;
    private final PaymentAccessService access;
    private final PaymentLedgerService ledger;
    private final PaymentProperties properties;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final RefundMapper refundMapper;

    @Override
    @Transactional
    public RefundResponse submit(CreateRefundRequest request) {
        CustomUserDetails principal = access.requirePrincipal();
        Reservation reservation = findReservationForUpdate(request.getBookingReference());
        access.requireCanPay(reservation, principal);

        Payment payment = findPaymentForUpdate(request.getPaymentId());
        if (!Objects.equals(payment.getReservation().getId(), reservation.getId())) {
            throw new BadRequestException("Payment does not belong to this reservation");
        }
        if (!payment.getPaymentStatus().isCollected()) {
            throw new ConflictException("Refunds can only be requested for collected payments");
        }

        BigDecimal amount = normalize(request.getAmount());
        BigDecimal eligible = ledger.eligibleRefundAmount(payment);
        if (amount.compareTo(eligible) > 0) {
            throw new BadRequestException("Refund amount exceeds eligible paid amount " + eligible);
        }

        String requestKey = trimToNull(request.getRequestKey());
        if (requestKey != null) {
            Refund existing = refundRepository.findByRequestKey(requestKey).orElse(null);
            if (existing != null) {
                validateSameRequest(existing, reservation, payment, amount);
                return refundMapper.toResponse(existing);
            }
        }

        User requester = access.requireUser(principal);
        Refund refund = refundMapper.toEntity(request, payment, reservation, requester);
        refund.setRefundReference(generateRefundReference());
        Refund saved = refundRepository.saveAndFlush(refund);
        auditService.record(requester, "REFUND_REQUESTED", "Refund", saved.getId(),
                java.util.Map.of(),
                java.util.Map.of(
                        "amount", saved.getAmount(),
                        "currency", saved.getCurrency(),
                        "status", saved.getRefundStatus().name(),
                        "refundReference", saved.getRefundReference()),
                "Refund requested for payment " + payment.getId());
        notifyCustomer(reservation, saved, "Refund request submitted");
        return refundMapper.toResponse(saved);
    }

    @Override
    public RefundResponse getById(Long refundId) {
        CustomUserDetails principal = access.requirePrincipal();
        Refund refund = findRefund(refundId);
        access.requireCanView(refund.getReservation(), principal);
        return refundMapper.toResponse(refund);
    }

    @Override
    public PageResponse<RefundResponse> getHistory(String bookingReference, Pageable pageable) {
        CustomUserDetails principal = access.requirePrincipal();
        Page<Refund> page;
        if (StringUtils.hasText(bookingReference)) {
            Reservation reservation = findReservation(bookingReference);
            access.requireCanView(reservation, principal);
            page = refundRepository.findByReservationIdOrderByCreatedAtDesc(reservation.getId(), pageable);
        } else if (access.isCustomer(principal)) {
            page = refundRepository.findByReservationCustomerIdOrderByCreatedAtDesc(principal.getId(), pageable);
        } else {
            access.requireOperationalStaff(principal);
            page = refundRepository.findAll(pageable);
        }
        return PageResponse.from(page, refundMapper::toResponse);
    }

    @Override
    @Transactional
    public RefundResponse approve(Long refundId, RefundDecisionRequest request) {
        return decide(refundId, RefundStatus.APPROVED, "Refund approved");
    }

    @Override
    @Transactional
    public RefundResponse reject(Long refundId, RefundDecisionRequest request) {
        return decide(refundId, RefundStatus.REJECTED, "Refund rejected");
    }

    @Override
    @Transactional
    public RefundResponse process(Long refundId, RefundDecisionRequest request) {
        CustomUserDetails principal = access.requirePrincipal();
        access.requireAdmin(principal);

        Refund refund = findRefundForUpdate(refundId);
        if (refund.getRefundStatus() != RefundStatus.APPROVED) {
            throw new ConflictException("Only approved refunds can be processed");
        }

        Payment payment = findPaymentForUpdate(refund.getPayment().getId());
        BigDecimal otherReserved = ledger.reservedRefundAmount(payment.getId())
                .subtract(refund.getAmount())
                .max(BigDecimal.ZERO);
        if (refund.getAmount().compareTo(normalize(payment.getAmount()).subtract(otherReserved)) > 0) {
            throw new ConflictException("Refund amount exceeds eligible paid amount");
        }

        BigDecimal processedAfter = ledger.processedRefundAmount(payment.getId()).add(refund.getAmount());
        PaymentStatus paymentStatus = processedAfter.compareTo(normalize(payment.getAmount())) >= 0
                ? PaymentStatus.REFUNDED
                : PaymentStatus.PARTIALLY_REFUNDED;
        if (!payment.getPaymentStatus().canTransitionTo(paymentStatus)) {
            throw new ConflictException("Invalid payment status transition while processing refund");
        }

        User reviewer = access.requireUser(principal);
        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        if (refund.getReviewedBy() == null) {
            refund.setReviewedBy(reviewer);
        }
        if (refund.getReviewedAt() == null) {
            refund.setReviewedAt(now);
        }
        refund.setRefundStatus(RefundStatus.PROCESSED);
        refund.setCompletedAt(now);
        if (StringUtils.hasText(request.getRefundReference())) {
            refund.setRefundReference(request.getRefundReference().trim());
        } else if (refund.getRefundReference() == null) {
            refund.setRefundReference(generateRefundReference());
        }

        payment.setPaymentStatus(paymentStatus);
        payment.setVerifiedBy(reviewer);
        paymentRepository.saveAndFlush(payment);

        Refund saved = refundRepository.saveAndFlush(refund);
        auditService.record(reviewer, "REFUND_PROCESSED", "Refund", saved.getId(),
                java.util.Map.of("status", RefundStatus.APPROVED.name()),
                java.util.Map.of(
                        "status", saved.getRefundStatus().name(),
                        "amount", saved.getAmount(),
                        "paymentStatus", paymentStatus.name()),
                "Refund processed; payment " + payment.getId() + " is now " + paymentStatus);
        notifyCustomer(saved.getReservation(), saved, "Refund processed");
        return refundMapper.toResponse(saved);
    }

    private RefundResponse decide(Long refundId, RefundStatus target, String notificationTitle) {
        CustomUserDetails principal = access.requirePrincipal();
        access.requireAdmin(principal);

        Refund refund = findRefundForUpdate(refundId);
        if (!refund.getRefundStatus().canTransitionTo(target)) {
            throw new ConflictException("Invalid refund status transition: "
                    + refund.getRefundStatus() + " -> " + target);
        }

        User reviewer = access.requireUser(principal);
        RefundStatus previousStatus = refund.getRefundStatus();
        refund.setRefundStatus(target);
        refund.setReviewedBy(reviewer);
        refund.setReviewedAt(LocalDateTime.now(ZoneOffset.UTC));
        Refund saved = refundRepository.saveAndFlush(refund);
        auditService.record(reviewer,
                target == RefundStatus.APPROVED ? "REFUND_APPROVED" : "REFUND_REJECTED",
                "Refund", saved.getId(),
                java.util.Map.of("status", previousStatus.name()),
                java.util.Map.of("status", target.name()),
                "Refund decision recorded");
        notifyCustomer(saved.getReservation(), saved, notificationTitle);
        return refundMapper.toResponse(saved);
    }

    private void validateSameRequest(Refund existing, Reservation reservation, Payment payment, BigDecimal amount) {
        if (!Objects.equals(existing.getReservation().getId(), reservation.getId())
                || !Objects.equals(existing.getPayment().getId(), payment.getId())
                || existing.getAmount().compareTo(amount) != 0) {
            throw new ConflictException("Request key was used for a different refund");
        }
    }

    private String generateRefundReference() {
        String reference;
        do {
            reference = properties.getRefundReferencePrefix() + "-" + Year.now(ZoneOffset.UTC).getValue() + "-"
                    + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
        } while (refundRepository.existsByRefundReference(reference));
        return reference;
    }

    private void notifyCustomer(Reservation reservation, Refund refund, String title) {
        notificationService.notifyUser(
                reservation.getCustomer().getId(),
                NotificationType.PAYMENT,
                title,
                "Refund request " + refund.getRefundReference() + " for reservation "
                        + reservation.getBookingReference() + " is now " + refund.getRefundStatus() + ".",
                "REFUND",
                refund.getId()
        );
    }

    private Refund findRefund(Long refundId) {
        return refundRepository.findById(refundId)
                .orElseThrow(() -> new ResourceNotFoundException("Refund request not found"));
    }

    private Refund findRefundForUpdate(Long refundId) {
        return refundRepository.findByIdForUpdate(refundId)
                .orElseThrow(() -> new ResourceNotFoundException("Refund request not found"));
    }

    private Payment findPaymentForUpdate(Long paymentId) {
        return paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
    }

    private Reservation findReservation(String bookingReference) {
        return reservationRepository.findByBookingReference(bookingReference)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
    }

    private Reservation findReservationForUpdate(String bookingReference) {
        return reservationRepository.findByBookingReferenceForUpdate(bookingReference)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
    }

    private BigDecimal normalize(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
