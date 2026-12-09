package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.room.AvailableRoomResponse;
import com.hotel.hotel_reservation_system.enums.RoomStatus;
import com.hotel.hotel_reservation_system.service.RoomService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/room-inventory")
@RequiredArgsConstructor
public class RoomInventoryController {

    private final RoomService roomService;

    @GetMapping
    public ApiResponse<List<AvailableRoomResponse>> getInventory(
            @RequestParam(required = false) Long roomTypeId,
            @RequestParam(required = false) RoomStatus status) {
        return ApiResponse.success(roomService.getInventory(roomTypeId, status));
    }

    @GetMapping("/{roomTypeId}")
    public ApiResponse<List<AvailableRoomResponse>> getInventoryByRoomType(@PathVariable Long roomTypeId) {
        return ApiResponse.success(roomService.getInventory(roomTypeId, null));
    }
}
