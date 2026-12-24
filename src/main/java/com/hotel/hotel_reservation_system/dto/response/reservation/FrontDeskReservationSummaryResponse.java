package com.hotel.hotel_reservation_system.dto.response.reservation;

import com.hotel.hotel_reservation_system.enums.ReservationSource;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FrontDeskReservationSummaryResponse {
    private String bookingReference;
    private ReservationStatus status;
    private ReservationSource source;
    private Long roomTypeId;
    private String roomTypeName;
    private LocalDate checkInDate;
    private LocalDate checkOutDate;
    private Integer roomQuantity;
    private Integer guestCount;
    private String primaryGuestName;
    private String primaryGuestEmail;
    private String primaryGuestPhone;
    private String assignedRoomNumber;
    private LocalDateTime createdAt;
}
