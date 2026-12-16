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
public class ReservationDetailResponse {

    private String bookingReference;
    private ReservationStatus status;
    private ReservationSource source;
    private Long customerId;
    private RoomTypeResponse roomType;
    private LocalDate checkInDate;
    private LocalDate checkOutDate;
    private Integer adults;
    private Integer children;
    private Integer guestCount;
    private Integer roomQuantity;
    private ReservationGuestResponse guest;
    private String specialRequests;
    private String roomPreferences;
    private PriceBreakdownResponse price;
    private LocalDateTime pendingExpiresAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private List<ReservationTimelineResponse> timeline;
}
