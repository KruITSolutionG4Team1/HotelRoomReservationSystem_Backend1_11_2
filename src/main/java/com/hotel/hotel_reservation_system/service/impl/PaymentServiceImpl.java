package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.config.NLBankProperties;
import com.hotel.hotel_reservation_system.config.PaymentProperties;
import com.hotel.hotel_reservation_system.dto.request.payment.CreatePaymentIntentRequest;
import com.hotel.hotel_reservation_system.dto.request.payment.CreatePaymentRequest;
import com.hotel.hotel_reservation_system.dto.request.payment.SettlementRequest;
import com.hotel.hotel_reservation_system.dto.request.payment.UpdatePaymentStatusRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.NLBankCheckoutResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.PaymentIntentResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.PaymentResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.ReservationBalanceResponse;
import com.hotel.hotel_reservation_system.enums.NotificationType;
import com.hotel.hotel_reservation_system.enums.PaymentMethod;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.enums.PaymentType;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.mapper.PaymentMapper;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.PaymentRepository;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.service.AuditService;
import com.hotel.hotel_reservation_system.service.NLBankClient;
import com.hotel.hotel_reservation_system.service.NotificationService;
import com.hotel.hotel_reservation_system.service.PaymentAccessService;
import com.hotel.hotel_reservation_system.service.PaymentLedgerService;
import com.hotel.hotel_reservation_system.service.PaymentService;
import com.hotel.hotel_reservation_system.service.PaymentSimulationService;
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
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PaymentServiceImpl implements PaymentService {

    private static final Set<ReservationStatus> PAYABLE_STATUSES = EnumSet.of(
            ReservationStatus.PENDING,
            ReservationStatus.CONFIRMED,
            ReservationStatus.CHECKED_IN
    );

    private final PaymentRepository paymentRepository;
    private final ReservationRepository reservationRepository;
    private final PaymentAccessService access;
    private final PaymentLedgerService ledger;
    private final PaymentSimulationService simulationService;
    private final NotificationService notificationService;
    private final AuditService auditService;
    private final PaymentMapper paymentMapper;
    private final PaymentProperties properties;
    private final NLBankClient nlBankClient;
    private final NLBankProperties nlBankProperties;

    @Override
    @Transactional
    public PaymentResponse recordPayment(CreatePaymentRequest request) {
        CustomUserDetails principal = access.requirePrincipal();
        access.requireOperationalStaff(principal);

        Reservation reservation = findReservationForUpdate(request.getBookingReference());
        validateReservationForPayment(reservation);

        BigDecimal amount = normalize(request.getAmount());
        validateAmount(reservation, amount);
        validateRecordedMethod(request.getPaymentMethod(), request.getTransactionReference());

        String idempotencyKey = trimToNull(request.getIdempotencyKey());
        if (idempotencyKey != null) {
            Payment existing = paymentRepository.findByIdempotencyKey(idempotencyKey).orElse(null);
            if (existing != null) {
                validateSameIntent(
                        existing,
                        reservation,
                        amount,
                        request.getPaymentMethod(),
                        request.getPaymentType()
                );
                return toResponse(existing);
            }
        }

        User recorder = access.requireUser(principal);
        Payment payment = paymentMapper.toEntity(request, reservation, recorder);
        markSuccessful(payment, recorder);
        Payment saved = paymentRepository.saveAndFlush(payment);
        auditService.record(recorder, "PAYMENT_RECORDED", "Payment", saved.getId(),
                java.util.Map.of(),
                java.util.Map.of(
                        "amount", saved.getAmount(),
                        "currency", saved.getCurrency(),
                        "method", saved.getPaymentMethod().name(),
                        "type", saved.getPaymentType().name(),
                        "status", saved.getPaymentStatus().name()),
                "Payment recorded for reservation " + reservation.getBookingReference());
        notifyCustomer(reservation, saved, "Payment received");
        return toResponse(saved);
    }

    @Override
    @Transactional
    public PaymentIntentResponse initiateSimulatedPayment(CreatePaymentIntentRequest request) {
        CustomUserDetails principal = access.requirePrincipal();
        Reservation reservation = findReservationForUpdate(request.getBookingReference());
        access.requireCanPay(reservation, principal);
        validateReservationForPayment(reservation);

        BigDecimal amount = normalize(request.getAmount());
        validateAmount(reservation, amount);

        String idempotencyKey = trimToNull(request.getIdempotencyKey());
        if (idempotencyKey != null) {
            Payment existing = paymentRepository.findByIdempotencyKey(idempotencyKey).orElse(null);
            if (existing != null) {
                validateSameIntent(
                        existing,
                        reservation,
                        amount,
                        PaymentMethod.SIMULATED_ONLINE,
                        request.getPaymentType()
                );
                if (existing.getPaymentStatus() != PaymentStatus.PENDING) {
                    throw new ConflictException("Idempotency key was already used for a settled payment");
                }
                return paymentMapper.toIntentResponse(existing);
            }
        }

        User payer = access.requireUser(principal);
        Payment payment = paymentMapper.toSimulationEntity(
                request,
                reservation,
                payer,
                generateSimulationReference()
        );
        return paymentMapper.toIntentResponse(paymentRepository.saveAndFlush(payment));
    }

    @Override
    @Transactional
    public PaymentResponse settleSimulatedPayment(Long paymentId, SettlementRequest request) {
        CustomUserDetails principal = access.requirePrincipal();
        Payment requestedPayment = findPayment(paymentId);
        Reservation reservation = findReservationForUpdate(requestedPayment.getReservation().getBookingReference());
        Payment payment = findPaymentForUpdate(paymentId);
        if (!Objects.equals(payment.getReservation().getId(), reservation.getId())) {
            throw new ConflictException("Payment reservation changed during settlement");
        }
        access.requireCanPay(reservation, principal);
        User payer = access.requireUser(principal);

        if (payment.getPaymentMethod() != PaymentMethod.SIMULATED_ONLINE) {
            throw new BadRequestException("This payment is not a simulated online payment");
        }
        if (payment.getPaymentStatus() != PaymentStatus.PENDING) {
            throw new ConflictException("Simulated payment has already been settled");
        }
        if (!Objects.equals(request.getSimulationReference(), payment.getTransactionReference())) {
            throw new BadRequestException("Simulation reference does not match this payment intent");
        }

        validateReservationForPayment(reservation);
        if (payment.getAmount().compareTo(ledger.getBalance(reservation).getOutstandingBalance()) > 0) {
            throw new ConflictException("Outstanding balance changed; create a new simulated payment intent");
        }

        PaymentSimulationService.SimulatedPaymentResult result = simulationService.authorize(
                payment.getTransactionReference(),
                payment.getAmount(),
                payment.getCurrency()
        );
        if (!result.approved()) {
            payment.setPaymentStatus(PaymentStatus.FAILED);
            Payment failed = paymentRepository.saveAndFlush(payment);
            auditService.record(payer, "PAYMENT_FAILED", "Payment", failed.getId(),
                    java.util.Map.of("status", PaymentStatus.PENDING.name()),
                    java.util.Map.of("status", PaymentStatus.FAILED.name()),
                    "Simulated payment declined");
            return toResponse(failed);
        }

        markSuccessful(payment, null);
        Payment saved = paymentRepository.saveAndFlush(payment);
        auditService.record(payer, "PAYMENT_SETTLED", "Payment", saved.getId(),
                java.util.Map.of("status", PaymentStatus.PENDING.name()),
                java.util.Map.of(
                        "status", saved.getPaymentStatus().name(),
                        "amount", saved.getAmount(),
                        "currency", saved.getCurrency()),
                "Simulated payment settled");
        notifyCustomer(reservation, saved, "Simulated payment received");
        return toResponse(saved);
    }

    @Override
    @Transactional
    public NLBankCheckoutResponse initiateNLBankPayment(CreatePaymentIntentRequest request) {
        requireNLBankEnabled();

        CustomUserDetails principal = access.requirePrincipal();
        Reservation reservation = findReservationForUpdate(request.getBookingReference());
        access.requireCanPay(reservation, principal);
        validateReservationForPayment(reservation);

        BigDecimal amount = normalize(request.getAmount());
        validateAmount(reservation, amount);
        String currency = validateNLBankCurrency(reservation);
        PaymentMethod method = validateNLBankMethod(request.getPaymentMethod());

        String idempotencyKey = trimToNull(request.getIdempotencyKey());
        if (idempotencyKey == null) {
            throw new BadRequestException("Idempotency key is required for NL Bank payments");
        }
        Payment existing = paymentRepository.findByIdempotencyKey(idempotencyKey).orElse(null);
        if (existing != null) {
            validateSameIntent(existing, reservation, amount, method, request.getPaymentType());
            if (existing.getPaymentStatus() != PaymentStatus.PENDING) {
                throw new ConflictException("Idempotency key was already used for a settled payment");
            }
            if (trimToNull(existing.getTransactionReference()) == null) {
                throw new ConflictException("NL Bank payment intent is still being created; retry with the same key");
            }
            return toCheckoutResponse(existing, null);
        }

        User payer = access.requireUser(principal);
        Payment payment = paymentMapper.toNLBankEntity(request, reservation, payer, method);
        payment = paymentRepository.saveAndFlush(payment);

        long amountMinor = toMinorUnits(payment.getAmount(), currency);
        NLBankClient.NLBankIntent intent = nlBankClient.createIntent(
                amountMinor,
                currency,
                NLBankClient.externalOrderIdFor(idempotencyKey),
                "Reservation " + reservation.getBookingReference(),
                idempotencyKey
        );
        validateCreateResponse(intent, amountMinor, currency, idempotencyKey);

        payment.setTransactionReference(intent.id());
        payment.setNlbankCheckoutUrl(intent.checkoutUrl());
        Payment saved = paymentRepository.saveAndFlush(payment);
        auditService.record(payer, "NL_BANK_INTENT_CREATED", "Payment", saved.getId(),
                java.util.Map.of(),
                java.util.Map.of(
                        "amountMinor", amountMinor,
                        "currency", currency,
                        "intentId", intent.id()),
                "NL Bank payment intent created for reservation " + reservation.getBookingReference());
        return toCheckoutResponse(saved, intent);
    }

    @Override
    @Transactional
    public PaymentResponse verifyNLBankPayment(Long paymentId) {
        requireNLBankEnabled();

        CustomUserDetails principal = access.requirePrincipal();
        Payment payment = findPayment(paymentId);
        Reservation reservation = findReservationForUpdate(payment.getReservation().getBookingReference());
        access.requireCanPay(reservation, principal);
        User actor = access.requireUser(principal);
        return reconcileNLBank(paymentId, reservation, actor, actor);
    }

    @Override
    @Transactional
    public PaymentResponse reconcileNLBankPayment(Long paymentId) {
        requireNLBankEnabled();

        Payment payment = findPayment(paymentId);
        Reservation reservation = findReservationForUpdate(payment.getReservation().getBookingReference());
        return reconcileNLBank(paymentId, reservation, payment.getRecordedBy(), null);
    }

    private PaymentResponse reconcileNLBank(Long paymentId, Reservation reservation,
                                            User auditActor, User verifier) {
        Payment locked = findPaymentForUpdate(paymentId);
        if (!Objects.equals(locked.getReservation().getId(), reservation.getId())) {
            throw new ConflictException("Payment reservation changed during verification");
        }

        if (locked.getPaymentMethod() != PaymentMethod.BANK_TRANSFER
                && locked.getPaymentMethod() != PaymentMethod.KHQR) {
            throw new BadRequestException("This payment is not an NL Bank payment");
        }
        if (trimToNull(locked.getNlbankCheckoutUrl()) == null) {
            throw new BadRequestException("This payment was not created through the NL Bank workflow");
        }
        if (locked.getPaymentStatus() == PaymentStatus.SUCCESSFUL) {
            return toResponse(locked);
        }
        if (locked.getPaymentStatus() != PaymentStatus.PENDING) {
            throw new ConflictException("NL Bank payment is no longer awaiting verification");
        }
        String intentId = trimToNull(locked.getTransactionReference());
        if (intentId == null) {
            throw new ConflictException("NL Bank payment intent was not created");
        }
        validateReservationForPayment(reservation);
        if (locked.getAmount().compareTo(ledger.getBalance(reservation).getOutstandingBalance()) > 0) {
            throw new ConflictException("Outstanding balance changed; create a new NL Bank payment intent");
        }

        NLBankClient.NLBankIntent intent = nlBankClient.getIntent(intentId);
        verifyIntentMatches(intent, locked);

        User auditUser = auditActor != null ? auditActor : locked.getRecordedBy();
        String status = intent.status() == null ? "" : intent.status();
        switch (status) {
            case "succeeded" -> {
                markSuccessful(locked, verifier);
                Payment saved = paymentRepository.saveAndFlush(locked);
                if (auditUser != null) {
                    auditService.record(auditUser, "PAYMENT_SETTLED", "Payment", saved.getId(),
                            java.util.Map.of("status", PaymentStatus.PENDING.name()),
                            java.util.Map.of(
                                    "status", saved.getPaymentStatus().name(),
                                    "amount", saved.getAmount(),
                                    "currency", saved.getCurrency()),
                            "NL Bank payment verified");
                }
                notifyCustomer(reservation, saved, "NL Bank payment received");
                return toResponse(saved);
            }
            case "failed", "expired", "canceled" -> {
                locked.setPaymentStatus(PaymentStatus.FAILED);
                locked.setVerifiedBy(verifier);
                Payment saved = paymentRepository.saveAndFlush(locked);
                if (auditUser != null) {
                    auditService.record(auditUser, "PAYMENT_FAILED", "Payment", saved.getId(),
                            java.util.Map.of("status", PaymentStatus.PENDING.name()),
                            java.util.Map.of("status", PaymentStatus.FAILED.name()),
                            "NL Bank payment " + status);
                }
                return toResponse(saved);
            }
            case "requires_payment" -> {
                return toResponse(locked);
            }
            default -> throw new BadRequestException("NL Bank returned an unknown payment status: " + status);
        }
    }

    private void requireNLBankEnabled() {
        if (!nlBankProperties.isEnabled()) {
            throw new BadRequestException("NL Bank payments are disabled");
        }
        if (!nlBankProperties.isConfigured()) {
            throw new BadRequestException("NL Bank payments are not configured (missing merchant id or API key)");
        }
    }

    private String validateNLBankCurrency(Reservation reservation) {
        String currency = trimToNull(reservation.getCurrency());
        if (currency == null || (!"USD".equalsIgnoreCase(currency) && !"KHR".equalsIgnoreCase(currency))) {
            throw new BadRequestException("NL Bank payments support USD or KHR only");
        }
        currency = currency.toUpperCase(Locale.ROOT);
        String configured = trimToNull(nlBankProperties.getCurrency());
        if (configured != null && !configured.equalsIgnoreCase(currency)) {
            throw new BadRequestException("Reservation currency " + currency
                    + " does not match the configured NL Bank currency " + configured.toUpperCase(Locale.ROOT));
        }
        return currency;
    }

    private PaymentMethod validateNLBankMethod(PaymentMethod method) {
        if (method != PaymentMethod.BANK_TRANSFER && method != PaymentMethod.KHQR) {
            throw new BadRequestException("NL Bank payments require payment method BANK_TRANSFER or KHQR");
        }
        return method;
    }

    private long toMinorUnits(BigDecimal amount, String currency) {
        BigDecimal minor = "KHR".equalsIgnoreCase(currency)
                ? amount.setScale(0, RoundingMode.HALF_UP)
                : amount.movePointRight(2).setScale(0, RoundingMode.HALF_UP);
        try {
            return minor.longValueExact();
        } catch (ArithmeticException exception) {
            throw new BadRequestException("Payment amount is too large for NL Bank");
        }
    }

    /**
     * Critical rule from the NL Bank guide: validate every identifying field of the
     * create response before showing the checkout to a customer.
     */
    private void validateCreateResponse(NLBankClient.NLBankIntent intent, long expectedMinor,
                                        String currency, String expectedOrderId) {
        if (intent == null || trimToNull(intent.id()) == null) {
            throw new BadRequestException("NL Bank response is missing a payment id");
        }
        if (!Objects.equals(trimToNull(nlBankProperties.getMerchantId()), trimToNull(intent.merchantId()))) {
            throw new BadRequestException("NL Bank merchant id mismatch");
        }
        if (!Objects.equals(expectedOrderId, intent.externalOrderId())) {
            throw new BadRequestException("NL Bank order reference mismatch");
        }
        if (intent.amountMinor() == null || intent.amountMinor() != expectedMinor) {
            throw new BadRequestException("NL Bank amount mismatch");
        }
        if (!currency.equalsIgnoreCase(intent.currency())) {
            throw new BadRequestException("NL Bank currency mismatch");
        }
        String checkoutUrl = trimToNull(intent.checkoutUrl());
        String origin = trimToNull(nlBankProperties.getCheckoutOrigin());
        if (checkoutUrl == null || origin == null || !checkoutUrl.startsWith(origin)) {
            throw new BadRequestException("NL Bank checkout url origin mismatch");
        }
    }

    /**
     * Critical rule from the NL Bank guide: mark paid only when every stored field
     * matches the bank response AND status is succeeded. Never trust the browser.
     */
    private void verifyIntentMatches(NLBankClient.NLBankIntent intent, Payment payment) {
        if (intent == null || trimToNull(intent.id()) == null
                || !Objects.equals(intent.id(), trimToNull(payment.getTransactionReference()))) {
            throw new BadRequestException("NL Bank verification failed: payment id mismatch");
        }
        if (!Objects.equals(trimToNull(nlBankProperties.getMerchantId()), trimToNull(intent.merchantId()))) {
            throw new BadRequestException("NL Bank verification failed: merchant id mismatch");
        }
        if (!Objects.equals(trimToNull(payment.getIdempotencyKey()), trimToNull(intent.externalOrderId()))) {
            throw new BadRequestException("NL Bank verification failed: order reference mismatch");
        }
        long expectedMinor = toMinorUnits(payment.getAmount(), payment.getCurrency());
        if (intent.amountMinor() == null || intent.amountMinor() != expectedMinor) {
            throw new BadRequestException("NL Bank verification failed: amount mismatch");
        }
        if (payment.getCurrency() == null || !payment.getCurrency().equalsIgnoreCase(intent.currency())) {
            throw new BadRequestException("NL Bank verification failed: currency mismatch");
        }
    }

    private NLBankCheckoutResponse toCheckoutResponse(Payment payment, NLBankClient.NLBankIntent intent) {
        return NLBankCheckoutResponse.builder()
                .paymentId(payment.getId())
                .bookingReference(payment.getReservation().getBookingReference())
                .intentId(payment.getTransactionReference())
                .checkoutUrl(payment.getNlbankCheckoutUrl())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .paymentMethod(payment.getPaymentMethod())
                .paymentStatus(payment.getPaymentStatus())
                .expiresAt(intent == null ? null : intent.expiresAt())
                .message("Show this checkout URL to the customer. Only a backend verification with status "
                        + "'succeeded' marks the payment as received.")
                .build();
    }

    @Override
    @Transactional
    public PaymentResponse updateStatus(Long paymentId, UpdatePaymentStatusRequest request) {
        CustomUserDetails principal = access.requirePrincipal();
        access.requireOperationalStaff(principal);

        Payment payment = findPaymentForUpdate(paymentId);
        PaymentStatus target = request.getStatus();
        if (target == PaymentStatus.SUCCESSFUL) {
            throw new BadRequestException("Payments cannot be marked successful manually; record or settle a payment instead");
        }
        if (!payment.getPaymentStatus().canTransitionTo(target)) {
            throw new ConflictException("Invalid payment status transition: "
                    + payment.getPaymentStatus() + " -> " + target);
        }

        PaymentStatus previousStatus = payment.getPaymentStatus();
        payment.setPaymentStatus(target);
        if (target == PaymentStatus.FAILED || target == PaymentStatus.CANCELED || target == PaymentStatus.REVERSED) {
            payment.setVerifiedBy(access.requireUser(principal));
        }
        Payment saved = paymentRepository.saveAndFlush(payment);
        auditService.record(access.requireUser(principal), "PAYMENT_STATUS_CHANGED", "Payment", saved.getId(),
                java.util.Map.of("status", previousStatus.name()),
                java.util.Map.of("status", target.name()),
                "Payment status changed by staff");
        return toResponse(saved);
    }

    @Override
    public PaymentResponse getById(Long paymentId) {
        CustomUserDetails principal = access.requirePrincipal();
        Payment payment = findPayment(paymentId);
        access.requireCanView(payment.getReservation(), principal);
        return toResponse(payment);
    }

    @Override
    public List<PaymentResponse> getByReservation(String bookingReference) {
        CustomUserDetails principal = access.requirePrincipal();
        Reservation reservation = findReservation(bookingReference);
        access.requireCanView(reservation, principal);
        return paymentRepository.findByReservationIdOrderByCreatedAtDesc(reservation.getId())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    public PageResponse<PaymentResponse> getHistory(String bookingReference, Pageable pageable) {
        CustomUserDetails principal = access.requirePrincipal();
        Page<Payment> page;
        if (StringUtils.hasText(bookingReference)) {
            Reservation reservation = findReservation(bookingReference);
            access.requireCanView(reservation, principal);
            page = paymentRepository.findByReservationIdOrderByCreatedAtDesc(reservation.getId(), pageable);
        } else if (access.isCustomer(principal)) {
            page = paymentRepository.findByReservationCustomerIdOrderByCreatedAtDesc(principal.getId(), pageable);
        } else {
            access.requireOperationalStaff(principal);
            page = paymentRepository.findAll(pageable);
        }
        return PageResponse.from(page, this::toResponse);
    }

    @Override
    public ReservationBalanceResponse getBalance(String bookingReference) {
        CustomUserDetails principal = access.requirePrincipal();
        Reservation reservation = findReservation(bookingReference);
        access.requireCanView(reservation, principal);
        return ledger.getBalance(reservation);
    }

    private void validateReservationForPayment(Reservation reservation) {
        ReservationStatus status = reservation.getStatus();
        if (!PAYABLE_STATUSES.contains(status)) {
            throw new ConflictException("Payment cannot be recorded for a reservation in status " + status);
        }
        if (status == ReservationStatus.PENDING
                && reservation.getPendingExpiresAt() != null
                && !reservation.getPendingExpiresAt().isAfter(LocalDateTime.now(ZoneOffset.UTC))) {
            throw new ConflictException("Pending reservation has expired");
        }
    }

    private void validateAmount(Reservation reservation, BigDecimal amount) {
        if (amount.compareTo(properties.getMaxPaymentAmount()) > 0) {
            throw new BadRequestException("Payment amount exceeds the configured maximum");
        }
        BigDecimal outstanding = ledger.getBalance(reservation).getOutstandingBalance();
        if (amount.compareTo(outstanding) > 0) {
            throw new BadRequestException("Amount exceeds outstanding balance " + outstanding);
        }
    }

    private void validateRecordedMethod(PaymentMethod method, String transactionReference) {
        if (method == PaymentMethod.SIMULATED_ONLINE) {
            throw new BadRequestException("Use the simulated payment workflow for SIMULATED_ONLINE");
        }
        if (method == PaymentMethod.KHQR) {
            throw new BadRequestException("Use the NL Bank payment workflow for KHQR");
        }
        if (method == PaymentMethod.BANK_TRANSFER && !StringUtils.hasText(transactionReference)) {
            throw new BadRequestException("Bank transfer requires a transaction reference");
        }
    }

    private void validateSameIntent(
            Payment existing,
            Reservation reservation,
            BigDecimal amount,
            PaymentMethod method,
            PaymentType paymentType
    ) {
        if (!Objects.equals(existing.getReservation().getId(), reservation.getId())
                || existing.getAmount().compareTo(amount) != 0
                || existing.getPaymentMethod() != method
                || existing.getPaymentType() != paymentType) {
            throw new ConflictException("Idempotency key was used for a different payment");
        }
    }

    private void markSuccessful(Payment payment, User verifier) {
        payment.setPaymentStatus(PaymentStatus.SUCCESSFUL);
        payment.setPaidAt(LocalDateTime.now(ZoneOffset.UTC));
        payment.setReceiptNumber(generateReceiptNumber());
        payment.setVerifiedBy(verifier);
    }

    private String generateReceiptNumber() {
        String reference;
        do {
            reference = properties.getReceiptPrefix() + "-" + Year.now(ZoneOffset.UTC).getValue() + "-"
                    + UUID.randomUUID().toString().replace("-", "").substring(0, 8).toUpperCase(Locale.ROOT);
        } while (paymentRepository.existsByReceiptNumber(reference));
        return reference;
    }

    private String generateSimulationReference() {
        return properties.getSimulationReferencePrefix() + "-"
                + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase(Locale.ROOT);
    }

    private void notifyCustomer(Reservation reservation, Payment payment, String title) {
        notificationService.notifyUser(
                reservation.getCustomer().getId(),
                NotificationType.PAYMENT,
                title,
                "Payment " + payment.getAmount() + " " + payment.getCurrency()
                        + " was recorded for reservation " + reservation.getBookingReference() + ".",
                "PAYMENT",
                payment.getId()
        );
    }

    private PaymentResponse toResponse(Payment payment) {
        return paymentMapper.toResponse(payment, ledger.refundedAmount(payment.getId()));
    }

    private Reservation findReservation(String bookingReference) {
        return reservationRepository.findByBookingReference(bookingReference)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
    }

    private Reservation findReservationForUpdate(String bookingReference) {
        return reservationRepository.findByBookingReferenceForUpdate(bookingReference)
                .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
    }

    private Payment findPayment(Long paymentId) {
        return paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
    }

    private Payment findPaymentForUpdate(Long paymentId) {
        return paymentRepository.findByIdForUpdate(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
    }

    private BigDecimal normalize(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
