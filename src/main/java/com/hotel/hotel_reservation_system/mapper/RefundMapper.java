package com.hotel.hotel_reservation_system.mapper;

import com.hotel.hotel_reservation_system.dto.request.refund.CreateRefundRequest;
import com.hotel.hotel_reservation_system.dto.response.refund.RefundResponse;
import com.hotel.hotel_reservation_system.enums.RefundStatus;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.model.Refund;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.User;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;

import java.math.RoundingMode;

@Component
public class RefundMapper {

    public Refund toEntity(CreateRefundRequest request, Payment payment, Reservation reservation, User requestedBy) {
        Refund refund = new Refund();
        refund.setPayment(payment);
        refund.setReservation(reservation);
        refund.setAmount(request.getAmount().setScale(2, RoundingMode.HALF_UP));
        refund.setCurrency(reservation.getCurrency());
        refund.setReason(request.getReason().trim());
        refund.setRefundStatus(RefundStatus.PENDING);
        refund.setRequestedBy(requestedBy);
        refund.setRequestKey(request.getRequestKey());
        return refund;
    }

    public RefundResponse toResponse(Refund refund) {
        return RefundResponse.builder()
                .id(refund.getId())
                .refundReference(refund.getRefundReference())
                .bookingReference(refund.getReservation().getBookingReference())
                .paymentId(refund.getPayment().getId())
                .amount(refund.getAmount())
                .currency(refund.getCurrency())
                .reason(refund.getReason())
                .refundStatus(refund.getRefundStatus())
                .requestedBy(displayName(refund.getRequestedBy()))
                .reviewedBy(displayName(refund.getReviewedBy()))
                .reviewedAt(refund.getReviewedAt())
                .completedAt(refund.getCompletedAt())
                .createdAt(refund.getCreatedAt())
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
}
