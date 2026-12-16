package com.hotel.hotel_reservation_system.dto.response.availability;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.List;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AvailabilitySearchResponse {

    private LocalDate checkInDate;
    private LocalDate checkOutDate;
    private Integer adults;
    private Integer children;
    private Integer requestedRooms;
    private Integer totalNights;

    @Builder.Default
    private List<AvailableRoomTypeResponse> roomTypes = List.of();
}
