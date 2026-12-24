package com.hotel.hotel_reservation_system.dto.response.reservation;

import com.hotel.hotel_reservation_system.dto.response.room.RoomResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FrontDeskStayResponse {

    private Long stayId;
    private String bookingReference;
    private RoomResponse room;
    private LocalDateTime actualCheckIn;
    private LocalDateTime actualCheckOut;
    private Long checkedInById;
    private Long checkedOutById;
    private Long assignedById;
    private LocalDateTime assignedAt;
    private String notes;
}
