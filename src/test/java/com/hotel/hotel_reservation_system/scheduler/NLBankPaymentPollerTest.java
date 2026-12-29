package com.hotel.hotel_reservation_system.scheduler;

import com.hotel.hotel_reservation_system.config.NLBankProperties;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ServiceUnavailableException;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.repository.PaymentRepository;
import com.hotel.hotel_reservation_system.service.PaymentService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NLBankPaymentPollerTest {

    @Mock
    private PaymentRepository paymentRepository;
    @Mock
    private PaymentService paymentService;

    private NLBankProperties properties;
    private NLBankPaymentPoller poller;

    @BeforeEach
    void setUp() {
        properties = new NLBankProperties();
        properties.setEnabled(true);
        properties.setMerchantId("merchant-1");
        properties.setApiKey("sb_test.key");
        poller = new NLBankPaymentPoller(properties, paymentRepository, paymentService);
    }

    @Test
    void doesNothingWhenDisabled() {
        properties.setEnabled(false);

        poller.autoVerifyPendingPayments();

        verify(paymentRepository, never())
                .findByPaymentStatusAndNlbankCheckoutUrlNotNullAndCreatedAtAfter(any(), any());
        verify(paymentService, never()).reconcileNLBankPayment(anyLong());
    }

    @Test
    void reconcilesEachYoungPendingPayment() {
        when(paymentRepository.findByPaymentStatusAndNlbankCheckoutUrlNotNullAndCreatedAtAfter(
                eq(PaymentStatus.PENDING), any()))
                .thenReturn(List.of(payment(41L), payment(42L)));

        poller.autoVerifyPendingPayments();

        verify(paymentService).reconcileNLBankPayment(41L);
        verify(paymentService).reconcileNLBankPayment(42L);
    }

    @Test
    void retriesAfterBankIsUnavailable() {
        when(paymentRepository.findByPaymentStatusAndNlbankCheckoutUrlNotNullAndCreatedAtAfter(
                eq(PaymentStatus.PENDING), any()))
                .thenReturn(List.of(payment(41L)));
        when(paymentService.reconcileNLBankPayment(41L))
                .thenThrow(new ServiceUnavailableException("NL Bank is unreachable or timed out"))
                .thenReturn(null);

        poller.autoVerifyPendingPayments();
        poller.autoVerifyPendingPayments();

        verify(paymentService, times(2)).reconcileNLBankPayment(41L);
    }

    @Test
    void skipsPaymentAfterNonRetryableFailure() {
        when(paymentRepository.findByPaymentStatusAndNlbankCheckoutUrlNotNullAndCreatedAtAfter(
                eq(PaymentStatus.PENDING), any()))
                .thenReturn(List.of(payment(41L)));
        when(paymentService.reconcileNLBankPayment(41L))
                .thenThrow(new BadRequestException("NL Bank verification failed: amount mismatch"));

        poller.autoVerifyPendingPayments();
        poller.autoVerifyPendingPayments();

        verify(paymentService, times(1)).reconcileNLBankPayment(41L);
    }

    private static Payment payment(Long id) {
        Payment payment = new Payment();
        payment.setId(id);
        payment.setPaymentStatus(PaymentStatus.PENDING);
        payment.setNlbankCheckoutUrl("https://nl-bank.vercel.app/checkout/token");
        return payment;
    }
}
