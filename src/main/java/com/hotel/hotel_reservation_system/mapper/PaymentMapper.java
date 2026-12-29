package com.hotel.hotel_reservation_system.mapper;

import com.hotel.hotel_reservation_system.dto.request.payment.CreatePaymentIntentRequest;
import com.hotel.hotel_reservation_system.dto.request.payment.CreatePaymentRequest;
import com.hotel.hotel_reservation_system.dto.response.payment.PaymentIntentResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.PaymentResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.ReceiptResponse;
import com.hotel.hotel_reservation_system.enums.PaymentMethod;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.model.Hotel;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

@Component
@RequiredArgsConstructor
public class PaymentMapper {

    public Payment toEntity(CreatePaymentRequest request, Reservation reservation, User recordedBy) {
        Payment payment = new Payment();
        payment.setReservation(reservation);
        payment.setAmount(request.getAmount().setScale(2, java.math.RoundingMode.HALF_UP));
        payment.setCurrency(reservation.getCurrency());
        payment.setPaymentMethod(request.getPaymentMethod());
        payment.setPaymentType(request.getPaymentType());
        payment.setPaymentStatus(PaymentStatus.PENDING);
        payment.setTransactionReference(trimToNull(request.getTransactionReference()));
        payment.setIdempotencyKey(trimToNull(request.getIdempotencyKey()));
        payment.setRecordedBy(recordedBy);
        return payment;
    }

    public Payment toSimulationEntity(
            CreatePaymentIntentRequest request,
            Reservation reservation,
            User recordedBy,
            String simulationReference
    ) {
        Payment payment = new Payment();
        payment.setReservation(reservation);
        payment.setAmount(request.getAmount().setScale(2, java.math.RoundingMode.HALF_UP));
        payment.setCurrency(reservation.getCurrency());
        payment.setPaymentMethod(PaymentMethod.SIMULATED_ONLINE);
        payment.setPaymentType(request.getPaymentType());
        payment.setPaymentStatus(PaymentStatus.PENDING);
        payment.setTransactionReference(simulationReference);
        payment.setIdempotencyKey(trimToNull(request.getIdempotencyKey()));
        payment.setRecordedBy(recordedBy);
        return payment;
    }

    public Payment toNLBankEntity(CreatePaymentIntentRequest request, Reservation reservation, User payer,
                                  PaymentMethod method) {
        Payment payment = new Payment();
        payment.setReservation(reservation);
        payment.setAmount(request.getAmount().setScale(2, java.math.RoundingMode.HALF_UP));
        payment.setCurrency(reservation.getCurrency());
        payment.setPaymentMethod(method);
        payment.setPaymentType(request.getPaymentType());
        payment.setPaymentStatus(PaymentStatus.PENDING);
        payment.setIdempotencyKey(trimToNull(request.getIdempotencyKey()));
        payment.setRecordedBy(payer);
        return payment;
    }

    public PaymentResponse toResponse(Payment payment, BigDecimal refundedAmount) {
        return PaymentResponse.builder()
                .id(payment.getId())
                .bookingReference(payment.getReservation().getBookingReference())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .paymentType(payment.getPaymentType())
                .paymentMethod(payment.getPaymentMethod())
                .paymentStatus(payment.getPaymentStatus())
                .transactionReference(payment.getTransactionReference())
                .receiptNumber(payment.getReceiptNumber())
                .idempotencyKey(payment.getIdempotencyKey())
                .simulated(payment.getPaymentMethod().isSimulated())
                .refundedAmount(refundedAmount == null ? BigDecimal.ZERO : refundedAmount)
                .recordedBy(displayName(payment.getRecordedBy()))
                .verifiedBy(displayName(payment.getVerifiedBy()))
                .paidAt(payment.getPaidAt())
                .createdAt(payment.getCreatedAt())
                .build();
    }

    public PaymentIntentResponse toIntentResponse(Payment payment) {
        return PaymentIntentResponse.builder()
                .paymentId(payment.getId())
                .bookingReference(payment.getReservation().getBookingReference())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .paymentType(payment.getPaymentType())
                .paymentMethod(payment.getPaymentMethod())
                .paymentStatus(payment.getPaymentStatus())
                .simulationReference(payment.getTransactionReference())
                .simulated(true)
                .message("Simulated payment intent created. No real payment gateway or card data is involved.")
                .createdAt(payment.getCreatedAt())
                .build();
    }

    public ReceiptResponse toReceiptResponse(Payment payment, Hotel hotel) {
        return ReceiptResponse.builder()
                .receiptNumber(payment.getReceiptNumber())
                .hotelName(hotel == null || !StringUtils.hasText(hotel.getHotelName()) ? "Hotel" : hotel.getHotelName())
                .hotelAddress(hotel == null ? null : hotel.getAddress())
                .hotelCity(hotel == null ? null : hotel.getCity())
                .hotelCountry(hotel == null ? null : hotel.getCountry())
                .hotelPhone(hotel == null ? null : hotel.getPhone())
                .hotelEmail(hotel == null ? null : hotel.getEmail())
                .bookingReference(payment.getReservation().getBookingReference())
                .amount(payment.getAmount())
                .currency(payment.getCurrency())
                .paymentMethod(payment.getPaymentMethod())
                .transactionReference(payment.getTransactionReference())
                .paymentStatus(payment.getPaymentStatus())
                .transactionDate(payment.getPaidAt() == null ? payment.getCreatedAt() : payment.getPaidAt())
                .generatedAt(LocalDateTime.now(ZoneOffset.UTC))
                .simulated(payment.getPaymentMethod().isSimulated())
                .build();
    }

    private static String displayName(User user) {
        if (user == null) {
            return null;
        }
        if (StringUtils.hasText(user.getFullName())) {
            return user.getFullName();
        }
        return user.getEmail();
    }

    private static String trimToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
