package com.hotel.hotel_reservation_system.mapper;

import com.hotel.hotel_reservation_system.dto.request.reservation.CreateReservationRequest;
import com.hotel.hotel_reservation_system.dto.response.reservation.MyReservationDetailResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.MyReservationSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.PriceBreakdownResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationDetailResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationGuestResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationPaymentSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationTimelineResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskReservationSummaryResponse;
import com.hotel.hotel_reservation_system.enums.ReservationSource;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.model.Guest;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.ReservationStatusHistory;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
public class ReservationMapper {

    private final RoomMapper roomMapper;

    public Reservation toEntity(
            CreateReservationRequest request,
            User customer,
            RoomType roomType
    ) {
        Integer adults = request.getAdults();
        Integer children = request.getChildren() == null ? 0 : request.getChildren();

        Reservation reservation = new Reservation();
        reservation.setCustomer(customer);
        reservation.setRoomType(roomType);
        reservation.setCheckInDate(request.getCheckInDate());
        reservation.setCheckOutDate(request.getCheckOutDate());
        reservation.setAdults(adults);
        reservation.setChildren(children);
        reservation.setGuestCount(adults + children);
        reservation.setRoomQuantity(request.getRoomQuantity());
        reservation.setSpecialRequests(request.getSpecialRequests());
        reservation.setIdempotencyKey(request.getIdempotencyKey());
        reservation.setStatus(ReservationStatus.PENDING);
        reservation.setSource(ReservationSource.WEBSITE);
        return reservation;
    }

    public void applyPrice(Reservation reservation, PriceBreakdownResponse price) {
        reservation.setNightlyRate(price.getNightlyRate());
        reservation.setNumberOfNights(price.getNights());
        reservation.setSubtotal(price.getSubtotal());
        reservation.setAdditionalFees(price.getAdditionalFees());
        reservation.setDiscountAmount(price.getDiscountAmount());
        reservation.setTaxRate(price.getTaxRate());
        reservation.setTaxAmount(price.getTaxAmount());
        reservation.setTotalAmount(price.getTotalAmount());
        reservation.setCurrency(price.getCurrency());
    }

    public ReservationResponse toResponse(Reservation reservation) {
        return ReservationResponse.builder()
                .bookingReference(reservation.getBookingReference())
                .status(reservation.getStatus())
                .roomTypeId(reservation.getRoomType().getId())
                .checkInDate(reservation.getCheckInDate())
                .checkOutDate(reservation.getCheckOutDate())
                .guestCount(reservation.getGuestCount())
                .roomQuantity(reservation.getRoomQuantity())
                .totalAmount(reservation.getTotalAmount())
                .currency(reservation.getCurrency())
                .createdAt(reservation.getCreatedAt())
                .build();
    }

    public ReservationDetailResponse toDetailResponse(
            Reservation reservation,
            ReservationGuestResponse guest
    ) {
        return toDetailResponse(reservation, guest, List.of());
    }

    public ReservationDetailResponse toDetailResponse(
            Reservation reservation,
            ReservationGuestResponse guest,
            List<ReservationStatusHistory> history
    ) {
        return ReservationDetailResponse.builder()
                .bookingReference(reservation.getBookingReference())
                .status(reservation.getStatus())
                .source(reservation.getSource())
                .customerId(reservation.getCustomer().getId())
                .roomType(roomMapper.toResponse(reservation.getRoomType()))
                .checkInDate(reservation.getCheckInDate())
                .checkOutDate(reservation.getCheckOutDate())
                .adults(reservation.getAdults())
                .children(reservation.getChildren())
                .guestCount(reservation.getGuestCount())
                .roomQuantity(reservation.getRoomQuantity())
                .guest(guest)
                .specialRequests(reservation.getSpecialRequests())
                .roomPreferences(reservation.getRoomPreferences())
                .price(toPriceBreakdown(reservation))
                .pendingExpiresAt(reservation.getPendingExpiresAt())
                .createdAt(reservation.getCreatedAt())
                .updatedAt(reservation.getUpdatedAt())
                .timeline(history.stream().map(this::toTimelineResponse).toList())
                .build();
    }

    public ReservationTimelineResponse toTimelineResponse(ReservationStatusHistory history) {
        User changedBy = history.getChangedBy();
        String changedByName = changedBy == null
                ? "SYSTEM"
                : changedBy.getFullName() != null ? changedBy.getFullName() : changedBy.getEmail();
        return ReservationTimelineResponse.builder()
                .status(history.getNewStatus())
                .changedAt(history.getCreatedAt())
                .changedBy(changedByName)
                .reason(history.getReason())
                .build();
    }

    public ReservationGuestResponse toGuestResponse(Guest guest) {
        return ReservationGuestResponse.builder()
                .fullName(guest.getFullName())
                .email(guest.getEmail())
                .phone(guest.getPhone())
                .build();
    }

    public PriceBreakdownResponse toPriceBreakdown(Reservation reservation) {
        return PriceBreakdownResponse.builder()
                .nights(reservation.getNumberOfNights())
                .rooms(reservation.getRoomQuantity())
                .nightlyRate(reservation.getNightlyRate())
                .subtotal(reservation.getSubtotal())
                .additionalFees(reservation.getAdditionalFees())
                .discountAmount(reservation.getDiscountAmount())
                .taxRate(reservation.getTaxRate())
                .taxAmount(reservation.getTaxAmount())
                .totalAmount(reservation.getTotalAmount())
                .currency(reservation.getCurrency())
                .build();
    }

    public MyReservationSummaryResponse toMySummary(Reservation reservation) {
        return MyReservationSummaryResponse.builder()
                .bookingReference(reservation.getBookingReference())
                .status(reservation.getStatus())
                .roomTypeId(reservation.getRoomType().getId())
                .roomTypeName(reservation.getRoomType().getName())
                .checkInDate(reservation.getCheckInDate())
                .checkOutDate(reservation.getCheckOutDate())
                .roomQuantity(reservation.getRoomQuantity())
                .guestCount(reservation.getGuestCount())
                .totalAmount(reservation.getTotalAmount())
                .currency(reservation.getCurrency())
                .createdAt(reservation.getCreatedAt())
                .build();
    }

    public ReservationPaymentSummaryResponse toPaymentSummary(Payment payment) {
        if (payment == null) {
            return null;
        }
        return ReservationPaymentSummaryResponse.builder()
                .paymentId(payment.getId())
                .status(payment.getPaymentStatus())
                .amount(payment.getAmount())
                .receiptNumber(payment.getReceiptNumber())
                .paidAt(payment.getPaidAt())
                .build();
    }

    public MyReservationDetailResponse toMyDetail(
            Reservation reservation,
            ReservationPaymentSummaryResponse paymentSummary,
            List<ReservationStatusHistory> history
    ) {
        return toMyDetail(reservation, paymentSummary, null, history);
    }

    public MyReservationDetailResponse toMyDetail(
            Reservation reservation,
            ReservationPaymentSummaryResponse paymentSummary,
            ReservationGuestResponse guest,
            List<ReservationStatusHistory> history
    ) {
        return MyReservationDetailResponse.builder()
                .bookingReference(reservation.getBookingReference())
                .status(reservation.getStatus())
                .source(reservation.getSource())
                .roomType(roomMapper.toResponse(reservation.getRoomType()))
                .guest(guest)
                .checkInDate(reservation.getCheckInDate())
                .checkOutDate(reservation.getCheckOutDate())
                .adults(reservation.getAdults())
                .children(reservation.getChildren())
                .guestCount(reservation.getGuestCount())
                .roomQuantity(reservation.getRoomQuantity())
                .specialRequests(reservation.getSpecialRequests())
                .roomPreferences(reservation.getRoomPreferences())
                .price(toPriceBreakdown(reservation))
                .paymentSummary(paymentSummary)
                .pendingExpiresAt(reservation.getPendingExpiresAt())
                .createdAt(reservation.getCreatedAt())
                .updatedAt(reservation.getUpdatedAt())
                .timeline(history.stream().map(this::toTimelineResponse).toList())
                .build();
    }

    public FrontDeskReservationSummaryResponse toFrontDeskSummary(Reservation reservation, Guest primaryGuest) {
        return toFrontDeskSummary(reservation, primaryGuest, null);
    }

    public FrontDeskReservationSummaryResponse toFrontDeskSummary(
            Reservation reservation,
            Guest primaryGuest,
            String assignedRoomNumber
    ) {
        return FrontDeskReservationSummaryResponse.builder()
                .bookingReference(reservation.getBookingReference())
                .status(reservation.getStatus())
                .source(reservation.getSource())
                .roomTypeId(reservation.getRoomType().getId())
                .roomTypeName(reservation.getRoomType().getName())
                .checkInDate(reservation.getCheckInDate())
                .checkOutDate(reservation.getCheckOutDate())
                .roomQuantity(reservation.getRoomQuantity())
                .guestCount(reservation.getGuestCount())
                .primaryGuestName(primaryGuest == null ? null : primaryGuest.getFullName())
                .primaryGuestEmail(primaryGuest == null ? null : primaryGuest.getEmail())
                .primaryGuestPhone(primaryGuest == null ? null : primaryGuest.getPhone())
                .assignedRoomNumber(assignedRoomNumber)
                .createdAt(reservation.getCreatedAt())
                .build();
    }
}
