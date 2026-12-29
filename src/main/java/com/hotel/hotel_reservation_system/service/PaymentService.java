package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.payment.CreatePaymentIntentRequest;
import com.hotel.hotel_reservation_system.dto.request.payment.CreatePaymentRequest;
import com.hotel.hotel_reservation_system.dto.request.payment.SettlementRequest;
import com.hotel.hotel_reservation_system.dto.request.payment.UpdatePaymentStatusRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.NLBankCheckoutResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.PaymentIntentResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.PaymentResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.ReservationBalanceResponse;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface PaymentService {

    PaymentResponse recordPayment(CreatePaymentRequest request);

    PaymentIntentResponse initiateSimulatedPayment(CreatePaymentIntentRequest request);

    PaymentResponse settleSimulatedPayment(Long paymentId, SettlementRequest request);

    NLBankCheckoutResponse initiateNLBankPayment(CreatePaymentIntentRequest request);

    PaymentResponse verifyNLBankPayment(Long paymentId);

    /**
     * System-level NL Bank reconciliation used by the auto-verify poller:
     * no caller principal is required, so it must only be invoked by trusted code.
     */
    PaymentResponse reconcileNLBankPayment(Long paymentId);

    PaymentResponse updateStatus(Long paymentId, UpdatePaymentStatusRequest request);

    PaymentResponse getById(Long paymentId);

    List<PaymentResponse> getByReservation(String bookingReference);

    PageResponse<PaymentResponse> getHistory(String bookingReference, Pageable pageable);

    ReservationBalanceResponse getBalance(String bookingReference);
}
