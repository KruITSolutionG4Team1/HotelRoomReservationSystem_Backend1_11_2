package com.hotel.hotel_reservation_system.dto.request.reservation;

import com.hotel.hotel_reservation_system.dto.request.common.PaginationRequest;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
public class FrontDeskReservationSearchRequest extends PaginationRequest {

    @Size(max = 50)
    private String bookingReference;

    @Size(max = 150)
    private String guestName;

    @Size(max = 150)
    private String contact;

    private ReservationStatus status;

    private LocalDate checkInDate;

    private LocalDate checkOutDate;
}
