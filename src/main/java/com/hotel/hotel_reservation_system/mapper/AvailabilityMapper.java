package com.hotel.hotel_reservation_system.mapper;

import com.hotel.hotel_reservation_system.dto.request.availability.AvailabilitySearchRequest;
import com.hotel.hotel_reservation_system.dto.response.availability.AvailabilityInfoResponse;
import com.hotel.hotel_reservation_system.dto.response.availability.AvailabilitySearchResponse;
import com.hotel.hotel_reservation_system.dto.response.availability.AvailableRoomTypeResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.PriceBreakdownResponse;
import com.hotel.hotel_reservation_system.model.RoomType;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
@RequiredArgsConstructor
public class AvailabilityMapper {

    private final RoomMapper roomMapper;

    public AvailableRoomTypeResponse toAvailableRoomType(
            RoomType roomType,
            long availableRooms,
            PriceBreakdownResponse price
    ) {
        return AvailableRoomTypeResponse.builder()
                .roomType(roomMapper.toResponse(roomType))
                .availableRooms(availableRooms)
                .price(price)
                .build();
    }

    public AvailabilityInfoResponse toAvailabilityInfo(
            Long roomTypeId,
            LocalDate checkInDate,
            LocalDate checkOutDate,
            long eligibleRooms,
            long blockingRoomQuantity,
            long availableRooms
    ) {
        return AvailabilityInfoResponse.builder()
                .roomTypeId(roomTypeId)
                .checkInDate(checkInDate)
                .checkOutDate(checkOutDate)
                .eligibleRooms(eligibleRooms)
                .blockingRoomQuantity(blockingRoomQuantity)
                .availableRooms(availableRooms)
                .build();
    }

    public AvailabilitySearchResponse toSearchResponse(
            AvailabilitySearchRequest request,
            int totalNights,
            List<AvailableRoomTypeResponse> roomTypes
    ) {
        return AvailabilitySearchResponse.builder()
                .checkInDate(request.getCheckInDate())
                .checkOutDate(request.getCheckOutDate())
                .adults(request.getAdults())
                .children(request.getChildren())
                .requestedRooms(request.getRoomQuantity())
                .totalNights(totalNights)
                .roomTypes(roomTypes)
                .build();
    }
}
