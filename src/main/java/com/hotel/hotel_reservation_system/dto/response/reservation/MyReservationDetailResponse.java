package com.hotel.hotel_reservation_system.dto.response.reservation;

import com.hotel.hotel_reservation_system.dto.response.room.RoomTypeResponse;
import com.hotel.hotel_reservation_system.enums.ReservationSource;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MyReservationDetailResponse {
    private String bookingReference;
    private ReservationStatus status;
    private ReservationSource source;
    private RoomTypeResponse roomType;
    private ReservationGuestResponse guest;
    private LocalDate checkInDate;
    private LocalDate checkOutDate;
    private Integer adults;
    private Integer children;
    private Integer guestCount;
    private Integer roomQuantity;
    private String specialRequests;
    private String roomPreferences;
    private PriceBreakdownResponse price;
    private ReservationPaymentSummaryResponse paymentSummary;
    private LocalDateTime pendingExpiresAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<ReservationTimelineResponse> timeline;
}
