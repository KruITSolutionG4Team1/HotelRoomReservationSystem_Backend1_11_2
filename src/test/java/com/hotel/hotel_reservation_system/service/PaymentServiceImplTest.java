package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.payment.CreatePaymentIntentRequest;
import com.hotel.hotel_reservation_system.dto.request.payment.CreatePaymentRequest;
import com.hotel.hotel_reservation_system.dto.request.payment.SettlementRequest;
import com.hotel.hotel_reservation_system.dto.request.payment.UpdatePaymentStatusRequest;
import com.hotel.hotel_reservation_system.dto.response.payment.NLBankCheckoutResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.PaymentResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.ReservationBalanceResponse;
import com.hotel.hotel_reservation_system.config.NLBankProperties;
import com.hotel.hotel_reservation_system.config.PaymentProperties;
import com.hotel.hotel_reservation_system.enums.NotificationType;
import com.hotel.hotel_reservation_system.enums.PaymentMethod;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.enums.PaymentType;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ForbiddenException;
import com.hotel.hotel_reservation_system.mapper.PaymentMapper;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.PaymentRepository;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.service.impl.PaymentServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PaymentServiceImplTest {

    private static final String BOOKING_REFERENCE = "RS-20261217-TEST01";
    private static final String KEY = "11111111-1111-1111-1111-111111111111";
    private static final BigDecimal HUNDRED = new BigDecimal("100.00");

    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private PaymentAccessService access;
    @Mock
    private PaymentLedgerService ledger;
    @Mock
    private PaymentSimulationService simulationService;
    @Mock
    private NotificationService notificationService;
    @Mock
    private com.hotel.hotel_reservation_system.service.AuditService auditService;
    @Spy
    private PaymentMapper paymentMapper = new PaymentMapper();
    @Spy
    private PaymentProperties properties = new PaymentProperties();
    @Mock
    private NLBankClient nlBankClient;
    @Spy
    private NLBankProperties nlBankProperties = new NLBankProperties();

    @InjectMocks
    private PaymentServiceImpl paymentService;

    @Test
    void recordPaymentGeneratesReceiptAndNotifiesCustomer() {
        User staff = staff();
        Reservation reservation = reservation();
        when(access.requirePrincipal()).thenReturn(principal(staff));
        when(reservationRepository.findByBookingReferenceForUpdate(BOOKING_REFERENCE))
                .thenReturn(Optional.of(reservation));
        when(ledger.getBalance(reservation)).thenReturn(balance("400.00"));
        when(access.requireUser(any(CustomUserDetails.class))).thenReturn(staff);
        when(paymentRepository.existsByReceiptNumber(anyString())).thenReturn(false);
        when(paymentRepository.saveAndFlush(any(Payment.class))).thenAnswer(invocation -> {
            Payment payment = invocation.getArgument(0);
            payment.setId(11L);
            return payment;
        });
        when(ledger.refundedAmount(11L)).thenReturn(BigDecimal.ZERO.setScale(2));

        PaymentResponse response = paymentService.recordPayment(cashRequest(KEY));

        assertEquals(PaymentStatus.SUCCESSFUL, response.getPaymentStatus());
        assertEquals(HUNDRED, response.getAmount());
        assertTrue(response.getReceiptNumber().startsWith("RCPT-"));
        assertNotNull(response.getPaidAt());
        assertFalseSimulated(response);
        verify(notificationService).notifyUser(
                eq(7L), eq(NotificationType.PAYMENT), anyString(), anyString(), eq("PAYMENT"), eq(11L)
        );
    }

    @Test
    void recordPaymentRejectsCustomer() {
        CustomUserDetails customerPrincipal = principal(customer());
        when(access.requirePrincipal()).thenReturn(customerPrincipal);
        doThrow(new ForbiddenException("Front desk staff or admin access required"))
                .when(access).requireOperationalStaff(customerPrincipal);

        assertThrows(ForbiddenException.class, () -> paymentService.recordPayment(cashRequest(KEY)));
        verify(paymentRepository, never()).saveAndFlush(any());
    }

    @Test
    void recordPaymentRejectsAmountAboveOutstandingBalance() {
        Reservation reservation = reservation();
        when(access.requirePrincipal()).thenReturn(principal(staff()));
        when(reservationRepository.findByBookingReferenceForUpdate(BOOKING_REFERENCE))
                .thenReturn(Optional.of(reservation));
        when(ledger.getBalance(reservation)).thenReturn(balance("50.00"));

        assertThrows(BadRequestException.class, () -> paymentService.recordPayment(cashRequest(KEY)));
        verify(paymentRepository, never()).saveAndFlush(any());
    }

    @Test
    void recordPaymentReplaysIdempotentRequest() {
        String key = "11111111-1111-1111-1111-111111111111";
        Reservation reservation = reservation();
        Payment existing = payment(PaymentMethod.CASH, PaymentStatus.SUCCESSFUL, "BANK-REF-1");
        existing.setId(55L);
        existing.setReservation(reservation);
        existing.setAmount(HUNDRED);
        existing.setPaymentType(PaymentType.BALANCE);
        existing.setReceiptNumber("RCPT-2026-OLD1234");
        existing.setRecordedBy(staff());

        when(access.requirePrincipal()).thenReturn(principal(staff()));
        when(reservationRepository.findByBookingReferenceForUpdate(BOOKING_REFERENCE))
                .thenReturn(Optional.of(reservation));
        when(ledger.getBalance(reservation)).thenReturn(balance("400.00"));
        when(paymentRepository.findByIdempotencyKey(key)).thenReturn(Optional.of(existing));
        when(ledger.refundedAmount(55L)).thenReturn(BigDecimal.ZERO.setScale(2));

        PaymentResponse response = paymentService.recordPayment(cashRequest(key));

        assertEquals(55L, response.getId());
        assertEquals("RCPT-2026-OLD1234", response.getReceiptNumber());
        verify(paymentRepository, never()).saveAndFlush(any());
    }

    @Test
    void recordPaymentRejectsBankTransferWithoutReference() {
        Reservation reservation = reservation();
        CreatePaymentRequest request = cashRequest(KEY);
        request.setPaymentMethod(PaymentMethod.BANK_TRANSFER);
        when(access.requirePrincipal()).thenReturn(principal(staff()));
        when(reservationRepository.findByBookingReferenceForUpdate(BOOKING_REFERENCE))
                .thenReturn(Optional.of(reservation));
        when(ledger.getBalance(reservation)).thenReturn(balance("400.00"));

        assertThrows(BadRequestException.class, () -> paymentService.recordPayment(request));
    }

    @Test
    void initiateSimulatedPaymentCreatesPendingIntentWithoutReceipt() {
        Reservation reservation = reservation();
        when(access.requirePrincipal()).thenReturn(principal(customer()));
        when(reservationRepository.findByBookingReferenceForUpdate(BOOKING_REFERENCE)).thenReturn(Optional.of(reservation));
        when(ledger.getBalance(reservation)).thenReturn(balance("400.00"));
        when(access.requireUser(any(CustomUserDetails.class))).thenReturn(customer());
        when(paymentRepository.saveAndFlush(any(Payment.class))).thenAnswer(invocation -> {
            Payment payment = invocation.getArgument(0);
            payment.setId(21L);
            return payment;
        });

        var response = paymentService.initiateSimulatedPayment(simulatedRequest());

        assertEquals(PaymentStatus.PENDING, response.getPaymentStatus());
        assertEquals(PaymentMethod.SIMULATED_ONLINE, response.getPaymentMethod());
        assertTrue(response.getSimulationReference().startsWith("SIM-"));
        assertTrue(response.isSimulated());
    }

    @Test
    void settleSimulatedPaymentUsesBackendApprovedResultAndGeneratesReceipt() {
        Reservation reservation = reservation();
        Payment pending = payment(PaymentMethod.SIMULATED_ONLINE, PaymentStatus.PENDING, "SIM-ABC123");
        pending.setId(12L);
        pending.setReservation(reservation);
        pending.setAmount(HUNDRED);
        pending.setPaymentType(PaymentType.BALANCE);
        SettlementRequest request = new SettlementRequest();
        request.setSimulationReference("SIM-ABC123");

        when(access.requirePrincipal()).thenReturn(principal(customer()));
        when(paymentRepository.findById(12L)).thenReturn(Optional.of(pending));
        when(reservationRepository.findByBookingReferenceForUpdate(BOOKING_REFERENCE)).thenReturn(Optional.of(reservation));
        when(paymentRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(pending));
        when(ledger.getBalance(reservation)).thenReturn(balance("400.00"));
        when(simulationService.authorize("SIM-ABC123", HUNDRED, "USD")).thenReturn(
                new PaymentSimulationService.SimulatedPaymentResult(
                        true, "SIM-ABC123", LocalDateTime.now(ZoneOffset.UTC), "approved"
                )
        );
        when(paymentRepository.existsByReceiptNumber(anyString())).thenReturn(false);
        when(paymentRepository.saveAndFlush(pending)).thenReturn(pending);
        when(ledger.refundedAmount(12L)).thenReturn(BigDecimal.ZERO.setScale(2));

        PaymentResponse response = paymentService.settleSimulatedPayment(12L, request);

        assertEquals(PaymentStatus.SUCCESSFUL, response.getPaymentStatus());
        assertTrue(response.isSimulated());
        assertTrue(response.getReceiptNumber().startsWith("RCPT-"));
        verify(simulationService).authorize("SIM-ABC123", HUNDRED, "USD");
        InOrder order = inOrder(paymentRepository, reservationRepository);
        order.verify(paymentRepository).findById(12L);
        order.verify(reservationRepository).findByBookingReferenceForUpdate(BOOKING_REFERENCE);
        order.verify(paymentRepository).findByIdForUpdate(12L);
    }

    @Test
    void settleSimulatedPaymentRejectsMismatchedReference() {
        Reservation reservation = reservation();
        Payment pending = payment(PaymentMethod.SIMULATED_ONLINE, PaymentStatus.PENDING, "SIM-ABC123");
        pending.setId(12L);
        pending.setReservation(reservation);
        SettlementRequest request = new SettlementRequest();
        request.setSimulationReference("SIM-WRONG");

        when(access.requirePrincipal()).thenReturn(principal(customer()));
        when(paymentRepository.findById(12L)).thenReturn(Optional.of(pending));
        when(reservationRepository.findByBookingReferenceForUpdate(BOOKING_REFERENCE)).thenReturn(Optional.of(reservation));
        when(paymentRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(pending));

        assertThrows(BadRequestException.class, () -> paymentService.settleSimulatedPayment(12L, request));
        verify(simulationService, never()).authorize(anyString(), any(), anyString());
        verify(paymentRepository, never()).saveAndFlush(any());
    }

    @Test
    void initiateNLBankPaymentFailsWhenDisabled() {
        assertThrows(BadRequestException.class, () -> paymentService.initiateNLBankPayment(simulatedRequest()));
        verify(nlBankClient, never()).createIntent(anyLong(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void initiateNLBankPaymentRequiresIdempotencyKey() {
        enableNLBank();
        Reservation reservation = reservation();
        CreatePaymentIntentRequest request = nlRequest();
        request.setIdempotencyKey(null);

        when(access.requirePrincipal()).thenReturn(principal(customer()));
        when(reservationRepository.findByBookingReferenceForUpdate(BOOKING_REFERENCE))
                .thenReturn(Optional.of(reservation));
        when(ledger.getBalance(reservation)).thenReturn(balance("400.00"));

        assertThrows(BadRequestException.class, () -> paymentService.initiateNLBankPayment(request));
        verify(nlBankClient, never()).createIntent(anyLong(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void initiateNLBankPaymentCreatesPendingIntentWithCheckoutUrl() {
        enableNLBank();
        Reservation reservation = reservation();
        when(access.requirePrincipal()).thenReturn(principal(customer()));
        when(reservationRepository.findByBookingReferenceForUpdate(BOOKING_REFERENCE))
                .thenReturn(Optional.of(reservation));
        when(ledger.getBalance(reservation)).thenReturn(balance("400.00"));
        when(access.requireUser(any(CustomUserDetails.class))).thenReturn(customer());
        when(paymentRepository.saveAndFlush(any(Payment.class))).thenAnswer(invocation -> {
            Payment payment = invocation.getArgument(0);
            payment.setId(21L);
            return payment;
        });
        when(nlBankClient.createIntent(eq(10000L), eq("USD"), eq(KEY), anyString(), eq(KEY)))
                .thenReturn(nlBankIntent("INTENT-1", KEY, 10000L, "USD", "requires_payment"));

        NLBankCheckoutResponse response = paymentService.initiateNLBankPayment(nlRequest());

        assertEquals(21L, response.getPaymentId());
        assertEquals("INTENT-1", response.getIntentId());
        assertTrue(response.getCheckoutUrl().startsWith("https://nl-bank.vercel.app/checkout/"));
        assertEquals(PaymentMethod.BANK_TRANSFER, response.getPaymentMethod());
        assertEquals(PaymentStatus.PENDING, response.getPaymentStatus());
        assertEquals(HUNDRED, response.getAmount());
        assertEquals("USD", response.getCurrency());
        verify(auditService).record(any(), eq("NL_BANK_INTENT_CREATED"), eq("Payment"), eq(21L),
                any(), any(), anyString());
    }

    @Test
    void initiateNLBankPaymentReplaysPendingIntentByIdempotencyKey() {
        enableNLBank();
        Reservation reservation = reservation();
        Payment existing = payment(PaymentMethod.BANK_TRANSFER, PaymentStatus.PENDING, "INTENT-1");
        existing.setId(33L);
        existing.setReservation(reservation);
        existing.setAmount(HUNDRED);
        existing.setPaymentType(PaymentType.DEPOSIT);
        existing.setIdempotencyKey(KEY);
        existing.setNlbankCheckoutUrl("https://nl-bank.vercel.app/checkout/tok");

        when(access.requirePrincipal()).thenReturn(principal(customer()));
        when(reservationRepository.findByBookingReferenceForUpdate(BOOKING_REFERENCE))
                .thenReturn(Optional.of(reservation));
        when(ledger.getBalance(reservation)).thenReturn(balance("400.00"));
        when(paymentRepository.findByIdempotencyKey(KEY)).thenReturn(Optional.of(existing));

        NLBankCheckoutResponse response = paymentService.initiateNLBankPayment(nlRequest());

        assertEquals(33L, response.getPaymentId());
        assertEquals("INTENT-1", response.getIntentId());
        assertEquals("https://nl-bank.vercel.app/checkout/tok", response.getCheckoutUrl());
        verify(nlBankClient, never()).createIntent(anyLong(), anyString(), anyString(), anyString(), anyString());
        verify(paymentRepository, never()).saveAndFlush(any());
    }

    @Test
    void initiateNLBankPaymentRejectsUnsupportedCurrency() {
        enableNLBank();
        Reservation reservation = reservation();
        reservation.setCurrency("EUR");

        when(access.requirePrincipal()).thenReturn(principal(customer()));
        when(reservationRepository.findByBookingReferenceForUpdate(BOOKING_REFERENCE))
                .thenReturn(Optional.of(reservation));
        when(ledger.getBalance(reservation)).thenReturn(balance("400.00"));

        assertThrows(BadRequestException.class, () -> paymentService.initiateNLBankPayment(nlRequest()));
        verify(nlBankClient, never()).createIntent(anyLong(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void verifyNLBankPaymentMarksPaidOnlyOnVerifiedSuccess() {
        enableNLBank();
        Payment pending = nlBankPendingPayment();
        Reservation reservation = pending.getReservation();

        when(access.requirePrincipal()).thenReturn(principal(customer()));
        when(paymentRepository.findById(30L)).thenReturn(Optional.of(pending));
        when(reservationRepository.findByBookingReferenceForUpdate(BOOKING_REFERENCE))
                .thenReturn(Optional.of(reservation));
        when(paymentRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(pending));
        when(ledger.getBalance(reservation)).thenReturn(balance("400.00"));
        when(nlBankClient.getIntent("INTENT-1"))
                .thenReturn(nlBankIntent("INTENT-1", KEY, 10000L, "USD", "succeeded"));
        when(access.requireUser(any(CustomUserDetails.class))).thenReturn(customer());
        when(paymentRepository.existsByReceiptNumber(anyString())).thenReturn(false);
        when(paymentRepository.saveAndFlush(pending)).thenReturn(pending);
        when(ledger.refundedAmount(30L)).thenReturn(BigDecimal.ZERO.setScale(2));

        PaymentResponse response = paymentService.verifyNLBankPayment(30L);

        assertEquals(PaymentStatus.SUCCESSFUL, response.getPaymentStatus());
        assertTrue(response.getReceiptNumber().startsWith("RCPT-"));
        assertNotNull(response.getPaidAt());
        verify(notificationService).notifyUser(
                eq(7L), eq(NotificationType.PAYMENT), anyString(), anyString(), eq("PAYMENT"), eq(30L));
    }

    @Test
    void verifyNLBankPaymentFailsClosedOnAmountMismatch() {
        enableNLBank();
        Payment pending = nlBankPendingPayment();
        Reservation reservation = pending.getReservation();

        when(access.requirePrincipal()).thenReturn(principal(customer()));
        when(paymentRepository.findById(30L)).thenReturn(Optional.of(pending));
        when(reservationRepository.findByBookingReferenceForUpdate(BOOKING_REFERENCE))
                .thenReturn(Optional.of(reservation));
        when(paymentRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(pending));
        when(ledger.getBalance(reservation)).thenReturn(balance("400.00"));
        when(nlBankClient.getIntent("INTENT-1"))
                .thenReturn(nlBankIntent("INTENT-1", KEY, 9999L, "USD", "succeeded"));

        assertThrows(BadRequestException.class, () -> paymentService.verifyNLBankPayment(30L));
        verify(paymentRepository, never()).saveAndFlush(any());
        verify(notificationService, never()).notifyUser(anyLong(), any(), anyString(), anyString(), anyString(), anyLong());
    }

    @Test
    void verifyNLBankPaymentKeepsPendingWhileStillRequiresPayment() {
        enableNLBank();
        Payment pending = nlBankPendingPayment();
        Reservation reservation = pending.getReservation();

        when(access.requirePrincipal()).thenReturn(principal(customer()));
        when(paymentRepository.findById(30L)).thenReturn(Optional.of(pending));
        when(reservationRepository.findByBookingReferenceForUpdate(BOOKING_REFERENCE))
                .thenReturn(Optional.of(reservation));
        when(paymentRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(pending));
        when(ledger.getBalance(reservation)).thenReturn(balance("400.00"));
        when(nlBankClient.getIntent("INTENT-1"))
                .thenReturn(nlBankIntent("INTENT-1", KEY, 10000L, "USD", "requires_payment"));
        when(ledger.refundedAmount(30L)).thenReturn(BigDecimal.ZERO.setScale(2));

        PaymentResponse response = paymentService.verifyNLBankPayment(30L);

        assertEquals(PaymentStatus.PENDING, response.getPaymentStatus());
        verify(paymentRepository, never()).saveAndFlush(any());
    }

    @Test
    void verifyNLBankPaymentMarksFailedWhenExpired() {
        enableNLBank();
        Payment pending = nlBankPendingPayment();
        Reservation reservation = pending.getReservation();

        when(access.requirePrincipal()).thenReturn(principal(customer()));
        when(paymentRepository.findById(30L)).thenReturn(Optional.of(pending));
        when(reservationRepository.findByBookingReferenceForUpdate(BOOKING_REFERENCE))
                .thenReturn(Optional.of(reservation));
        when(paymentRepository.findByIdForUpdate(30L)).thenReturn(Optional.of(pending));
        when(ledger.getBalance(reservation)).thenReturn(balance("400.00"));
        when(nlBankClient.getIntent("INTENT-1"))
                .thenReturn(nlBankIntent("INTENT-1", KEY, 10000L, "USD", "expired"));
        when(access.requireUser(any(CustomUserDetails.class))).thenReturn(customer());
        when(paymentRepository.saveAndFlush(pending)).thenReturn(pending);
        when(ledger.refundedAmount(30L)).thenReturn(BigDecimal.ZERO.setScale(2));

        PaymentResponse response = paymentService.verifyNLBankPayment(30L);

        assertEquals(PaymentStatus.FAILED, response.getPaymentStatus());
        assertNotNull(response.getVerifiedBy());
        verify(notificationService, never()).notifyUser(anyLong(), any(), anyString(), anyString(), anyString(), anyLong());
    }

    @Test
    void verifyNLBankPaymentRejectsNonNLBankPayment() {
        enableNLBank();
        Payment cash = payment(PaymentMethod.CASH, PaymentStatus.PENDING, null);
        cash.setId(31L);
        cash.setReservation(reservation());

        when(access.requirePrincipal()).thenReturn(principal(staff()));
        when(paymentRepository.findById(31L)).thenReturn(Optional.of(cash));
        when(reservationRepository.findByBookingReferenceForUpdate(BOOKING_REFERENCE))
                .thenReturn(Optional.of(cash.getReservation()));
        when(paymentRepository.findByIdForUpdate(31L)).thenReturn(Optional.of(cash));

        assertThrows(BadRequestException.class, () -> paymentService.verifyNLBankPayment(31L));
        verify(nlBankClient, never()).getIntent(anyString());
    }

    @Test
    void recordPaymentRejectsKHQRMethod() {
        CreatePaymentRequest request = cashRequest(KEY);
        request.setPaymentMethod(PaymentMethod.KHQR);

        when(access.requirePrincipal()).thenReturn(principal(staff()));
        when(reservationRepository.findByBookingReferenceForUpdate(BOOKING_REFERENCE))
                .thenReturn(Optional.of(reservation()));
        when(ledger.getBalance(any(Reservation.class))).thenReturn(balance("400.00"));

        assertThrows(BadRequestException.class, () -> paymentService.recordPayment(request));
    }

    @Test
    void initiateNLBankPaymentRequiresBankTransferOrKHQRMethod() {
        enableNLBank();
        Reservation reservation = reservation();
        CreatePaymentIntentRequest request = simulatedRequest();
        request.setPaymentMethod(PaymentMethod.CASH);

        when(access.requirePrincipal()).thenReturn(principal(customer()));
        when(reservationRepository.findByBookingReferenceForUpdate(BOOKING_REFERENCE))
                .thenReturn(Optional.of(reservation));
        when(ledger.getBalance(reservation)).thenReturn(balance("400.00"));

        assertThrows(BadRequestException.class, () -> paymentService.initiateNLBankPayment(request));
        verify(nlBankClient, never()).createIntent(anyLong(), anyString(), anyString(), anyString(), anyString());
    }

    @Test
    void updateStatusCannotMarkPaymentSuccessful() {
        Payment payment = payment(PaymentMethod.CASH, PaymentStatus.PENDING, null);
        payment.setId(13L);
        payment.setReservation(reservation());
        UpdatePaymentStatusRequest request = new UpdatePaymentStatusRequest();
        request.setStatus(PaymentStatus.SUCCESSFUL);

        when(access.requirePrincipal()).thenReturn(principal(staff()));
        when(paymentRepository.findByIdForUpdate(13L)).thenReturn(Optional.of(payment));

        assertThrows(BadRequestException.class, () -> paymentService.updateStatus(13L, request));
        verify(paymentRepository, never()).saveAndFlush(any());
    }

    @Test
    void updateStatusRejectsInvalidTransition() {
        Payment payment = payment(PaymentMethod.CASH, PaymentStatus.SUCCESSFUL, "BANK-REF-2");
        payment.setId(14L);
        payment.setReservation(reservation());
        UpdatePaymentStatusRequest request = new UpdatePaymentStatusRequest();
        request.setStatus(PaymentStatus.FAILED);

        when(access.requirePrincipal()).thenReturn(principal(staff()));
        when(paymentRepository.findByIdForUpdate(14L)).thenReturn(Optional.of(payment));

        assertThrows(ConflictException.class, () -> paymentService.updateStatus(14L, request));
        verify(paymentRepository, never()).saveAndFlush(any());
    }

    private static void assertFalseSimulated(PaymentResponse response) {
        assertTrue(!response.isSimulated());
    }

    private static CreatePaymentIntentRequest nlRequest() {
        CreatePaymentIntentRequest request = simulatedRequest();
        request.setPaymentMethod(PaymentMethod.BANK_TRANSFER);
        return request;
    }

    private void enableNLBank() {
        nlBankProperties.setEnabled(true);
        nlBankProperties.setMerchantId("merchant-1");
        nlBankProperties.setApiKey("sb_test.key");
    }

    private static NLBankClient.NLBankIntent nlBankIntent(String id, String externalOrderId,
                                                          long amountMinor, String currency, String status) {
        return new NLBankClient.NLBankIntent(
                id, "merchant-1", externalOrderId, amountMinor, currency, status,
                "https://nl-bank.vercel.app/checkout/token123", "2026-12-29T05:31:55Z");
    }

    private Payment nlBankPendingPayment() {
        Payment payment = payment(PaymentMethod.BANK_TRANSFER, PaymentStatus.PENDING, "INTENT-1");
        payment.setId(30L);
        payment.setReservation(reservation());
        payment.setAmount(HUNDRED);
        payment.setCurrency("USD");
        payment.setPaymentType(PaymentType.DEPOSIT);
        payment.setIdempotencyKey(KEY);
        payment.setNlbankCheckoutUrl("https://nl-bank.vercel.app/checkout/token123");
        return payment;
    }

    private static CreatePaymentRequest cashRequest(String idempotencyKey) {
        CreatePaymentRequest request = new CreatePaymentRequest();
        request.setBookingReference(BOOKING_REFERENCE);
        request.setAmount(HUNDRED);
        request.setPaymentMethod(PaymentMethod.CASH);
        request.setPaymentType(PaymentType.BALANCE);
        request.setIdempotencyKey(idempotencyKey);
        return request;
    }

    private static CreatePaymentIntentRequest simulatedRequest() {
        CreatePaymentIntentRequest request = new CreatePaymentIntentRequest();
        request.setBookingReference(BOOKING_REFERENCE);
        request.setAmount(HUNDRED);
        request.setPaymentType(PaymentType.DEPOSIT);
        request.setIdempotencyKey(KEY);
        return request;
    }

    private static Reservation reservation() {
        Reservation reservation = new Reservation();
        reservation.setId(3L);
        reservation.setBookingReference(BOOKING_REFERENCE);
        reservation.setCustomer(customer());
        reservation.setStatus(ReservationStatus.CONFIRMED);
        reservation.setTotalAmount(new BigDecimal("500.00"));
        reservation.setCurrency("USD");
        return reservation;
    }

    private static Payment payment(PaymentMethod method, PaymentStatus status, String transactionReference) {
        Payment payment = new Payment();
        payment.setPaymentMethod(method);
        payment.setPaymentStatus(status);
        payment.setPaymentType(PaymentType.BALANCE);
        payment.setTransactionReference(transactionReference);
        payment.setAmount(HUNDRED);
        payment.setCurrency("USD");
        return payment;
    }

    private static ReservationBalanceResponse balance(String outstanding) {
        return ReservationBalanceResponse.builder()
                .outstandingBalance(new BigDecimal(outstanding))
                .build();
    }

    private static User customer() {
        User user = new User();
        user.setId(7L);
        user.setFullName("Jane Doe");
        user.setEmail("jane@example.com");
        user.setRole(UserRole.CUSTOMER);
        return user;
    }

    private static User staff() {
        User user = new User();
        user.setId(9L);
        user.setFullName("Front Desk");
        user.setEmail("desk@example.com");
        user.setRole(UserRole.STAFF);
        user.setStaffDuty(StaffDuty.FRONT_DESK);
        return user;
    }

    private static CustomUserDetails principal(User user) {
        return new CustomUserDetails(user);
    }
}
