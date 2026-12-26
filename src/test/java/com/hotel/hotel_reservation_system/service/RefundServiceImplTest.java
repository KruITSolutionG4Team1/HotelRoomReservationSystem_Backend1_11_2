package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.config.PaymentProperties;
import com.hotel.hotel_reservation_system.dto.request.refund.CreateRefundRequest;
import com.hotel.hotel_reservation_system.dto.request.refund.RefundDecisionRequest;
import com.hotel.hotel_reservation_system.dto.response.refund.RefundResponse;
import com.hotel.hotel_reservation_system.enums.NotificationType;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.enums.RefundStatus;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ForbiddenException;
import com.hotel.hotel_reservation_system.mapper.RefundMapper;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.model.Refund;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.PaymentRepository;
import com.hotel.hotel_reservation_system.repository.RefundRepository;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.service.impl.RefundServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RefundServiceImplTest {

    private static final String BOOKING_REFERENCE = "RS-20261217-TEST01";
    private static final String REQUEST_KEY = "33333333-3333-3333-3333-333333333333";
    private static final BigDecimal HUNDRED = new BigDecimal("100.00");
    private static final BigDecimal FORTY = new BigDecimal("40.00");

    @Mock
    private RefundRepository refundRepository;
    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private PaymentAccessService access;
    @Mock
    private PaymentLedgerService ledger;
    @Mock
    private NotificationService notificationService;
    @Mock
    private com.hotel.hotel_reservation_system.service.AuditService auditService;
    @Spy
    private PaymentProperties properties = new PaymentProperties();
    @Spy
    private RefundMapper refundMapper = new RefundMapper();

    @InjectMocks
    private RefundServiceImpl refundService;

    @Test
    void submitRejectsRefundAboveEligiblePaidAmount() {
        Reservation reservation = reservation();
        Payment payment = paidPayment();
        when(access.requirePrincipal()).thenReturn(principal(customer()));
        when(reservationRepository.findByBookingReferenceForUpdate(BOOKING_REFERENCE))
                .thenReturn(Optional.of(reservation));
        when(paymentRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(payment));
        when(ledger.eligibleRefundAmount(payment)).thenReturn(FORTY);

        assertThrows(BadRequestException.class, () -> refundService.submit(refundRequest(HUNDRED)));
        verify(refundRepository, never()).saveAndFlush(any());
    }

    @Test
    void submitCreatesPendingRefundRequest() {
        Reservation reservation = reservation();
        Payment payment = paidPayment();
        when(access.requirePrincipal()).thenReturn(principal(customer()));
        when(reservationRepository.findByBookingReferenceForUpdate(BOOKING_REFERENCE))
                .thenReturn(Optional.of(reservation));
        when(paymentRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(payment));
        when(ledger.eligibleRefundAmount(payment)).thenReturn(HUNDRED);
        when(access.requireUser(any(CustomUserDetails.class))).thenReturn(customer());
        when(refundRepository.existsByRefundReference(anyString())).thenReturn(false);
        when(refundRepository.saveAndFlush(any(Refund.class))).thenAnswer(invocation -> {
            Refund refund = invocation.getArgument(0);
            refund.setId(9L);
            return refund;
        });

        RefundResponse response = refundService.submit(refundRequest(FORTY));

        assertEquals(RefundStatus.PENDING, response.getRefundStatus());
        assertTrue(response.getRefundReference().startsWith("RFND-"));
        assertEquals(FORTY, response.getAmount());
        verify(notificationService).notifyUser(
                eq(7L), eq(NotificationType.PAYMENT), anyString(), anyString(), eq("REFUND"), eq(9L)
        );
    }

    @Test
    void processPartialRefundMarksPaymentPartiallyRefunded() {
        Payment payment = paidPayment();
        Refund refund = refund(RefundStatus.APPROVED, FORTY, payment);
        when(access.requirePrincipal()).thenReturn(principal(admin()));
        when(refundRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(refund));
        when(paymentRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(payment));
        when(ledger.reservedRefundAmount(1L)).thenReturn(FORTY);
        when(ledger.processedRefundAmount(1L)).thenReturn(BigDecimal.ZERO.setScale(2));
        when(access.requireUser(any(CustomUserDetails.class))).thenReturn(admin());
        when(paymentRepository.saveAndFlush(payment)).thenReturn(payment);
        when(refundRepository.saveAndFlush(refund)).thenReturn(refund);

        RefundResponse response = refundService.process(9L, new RefundDecisionRequest());

        assertEquals(RefundStatus.PROCESSED, response.getRefundStatus());
        assertEquals(PaymentStatus.PARTIALLY_REFUNDED, payment.getPaymentStatus());
        verify(paymentRepository).saveAndFlush(payment);
    }

    @Test
    void processFullRefundMarksPaymentRefunded() {
        Payment payment = paidPayment();
        Refund refund = refund(RefundStatus.APPROVED, HUNDRED, payment);
        when(access.requirePrincipal()).thenReturn(principal(admin()));
        when(refundRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(refund));
        when(paymentRepository.findByIdForUpdate(1L)).thenReturn(Optional.of(payment));
        when(ledger.reservedRefundAmount(1L)).thenReturn(HUNDRED);
        when(ledger.processedRefundAmount(1L)).thenReturn(BigDecimal.ZERO.setScale(2));
        when(access.requireUser(any(CustomUserDetails.class))).thenReturn(admin());
        when(paymentRepository.saveAndFlush(payment)).thenReturn(payment);
        when(refundRepository.saveAndFlush(refund)).thenReturn(refund);

        refundService.process(9L, new RefundDecisionRequest());

        assertEquals(PaymentStatus.REFUNDED, payment.getPaymentStatus());
    }

    @Test
    void approveRejectsNonAdminUser() {
        CustomUserDetails customerPrincipal = principal(customer());
        when(access.requirePrincipal()).thenReturn(customerPrincipal);
        doThrow(new ForbiddenException("Admin access required")).when(access).requireAdmin(customerPrincipal);

        assertThrows(ForbiddenException.class, () -> refundService.approve(9L, new RefundDecisionRequest()));
        verify(refundRepository, never()).saveAndFlush(any());
    }

    @Test
    void rejectRejectsInvalidTransitionFromProcessed() {
        Payment payment = paidPayment();
        Refund refund = refund(RefundStatus.PROCESSED, FORTY, payment);
        when(access.requirePrincipal()).thenReturn(principal(admin()));
        when(refundRepository.findByIdForUpdate(9L)).thenReturn(Optional.of(refund));

        assertThrows(ConflictException.class, () -> refundService.reject(9L, new RefundDecisionRequest()));
        verify(refundRepository, never()).saveAndFlush(any());
    }

    private static CreateRefundRequest refundRequest(BigDecimal amount) {
        CreateRefundRequest request = new CreateRefundRequest();
        request.setBookingReference(BOOKING_REFERENCE);
        request.setPaymentId(1L);
        request.setAmount(amount);
        request.setReason("Customer canceled stay");
        request.setRequestKey(REQUEST_KEY);
        return request;
    }

    private static Reservation reservation() {
        Reservation reservation = new Reservation();
        reservation.setId(3L);
        reservation.setBookingReference(BOOKING_REFERENCE);
        reservation.setCustomer(customer());
        reservation.setStatus(ReservationStatus.CONFIRMED);
        reservation.setTotalAmount(HUNDRED);
        reservation.setCurrency("USD");
        return reservation;
    }

    private static Payment paidPayment() {
        Payment payment = new Payment();
        payment.setId(1L);
        payment.setReservation(reservation());
        payment.setAmount(HUNDRED);
        payment.setCurrency("USD");
        payment.setPaymentStatus(PaymentStatus.SUCCESSFUL);
        return payment;
    }

    private static Refund refund(RefundStatus status, BigDecimal amount, Payment payment) {
        Refund refund = new Refund();
        refund.setId(9L);
        refund.setPayment(payment);
        refund.setReservation(payment.getReservation());
        refund.setRequestedBy(customer());
        refund.setAmount(amount);
        refund.setCurrency("USD");
        refund.setReason("Customer canceled stay");
        refund.setRefundStatus(status);
        refund.setRefundReference("RFND-2026-OLD1234");
        return refund;
    }

    private static User customer() {
        User user = new User();
        user.setId(7L);
        user.setFullName("Jane Doe");
        user.setEmail("jane@example.com");
        user.setRole(UserRole.CUSTOMER);
        return user;
    }

    private static User admin() {
        User user = new User();
        user.setId(11L);
        user.setFullName("Admin");
        user.setEmail("admin@example.com");
        user.setRole(UserRole.ADMIN);
        return user;
    }

    private static CustomUserDetails principal(User user) {
        return new CustomUserDetails(user);
    }
}
