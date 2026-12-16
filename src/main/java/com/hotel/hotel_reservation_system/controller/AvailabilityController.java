package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.availability.AvailabilitySearchRequest;
import com.hotel.hotel_reservation_system.dto.response.availability.AvailabilityInfoResponse;
import com.hotel.hotel_reservation_system.dto.response.availability.AvailabilitySearchResponse;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.service.AvailabilityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/v1/availability")
@RequiredArgsConstructor
public class AvailabilityController {

    private final AvailabilityService availabilityService;

    @GetMapping("/search")
    public ApiResponse<AvailabilitySearchResponse> search(@Valid @ModelAttribute AvailabilitySearchRequest request) {
        return ApiResponse.success(availabilityService.search(request));
    }

    @GetMapping("/room-types/{roomTypeId}")
    public ApiResponse<AvailabilityInfoResponse> getAvailability(
            @PathVariable Long roomTypeId,
            @RequestParam LocalDate checkInDate,
            @RequestParam LocalDate checkOutDate
    ) {
        return ApiResponse.success(availabilityService.getAvailability(roomTypeId, checkInDate, checkOutDate));
    }
}
