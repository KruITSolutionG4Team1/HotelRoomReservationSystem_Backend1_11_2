package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.room.CreateRoomRequest;
import com.hotel.hotel_reservation_system.dto.request.room.RoomSearchRequest;
import com.hotel.hotel_reservation_system.dto.request.room.UpdateRoomActiveRequest;
import com.hotel.hotel_reservation_system.dto.request.room.UpdateRoomRequest;
import com.hotel.hotel_reservation_system.dto.request.room.UpdateRoomStatusRequest;
import com.hotel.hotel_reservation_system.dto.request.room.UpdateRoomTypeAssignmentRequest;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomDetailResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomStatusHistoryResponse;
import com.hotel.hotel_reservation_system.service.RoomService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') or hasRole('STAFF')")
@RequestMapping("/api/v1/rooms")
@RequiredArgsConstructor
public class RoomController {

    private final RoomService roomService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RoomDetailResponse>> create(@Valid @RequestBody CreateRoomRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Room created", roomService.create(request)));
    }

    @GetMapping
    public ApiResponse<PageResponse<RoomResponse>> findAll(@Valid @ModelAttribute RoomSearchRequest request) {
        return ApiResponse.success(roomService.findAll(request));
    }

    @GetMapping("/{id}")
    public ApiResponse<RoomDetailResponse> findById(@PathVariable Long id) {
        return ApiResponse.success(roomService.findById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<RoomDetailResponse> update(@PathVariable Long id, @Valid @RequestBody UpdateRoomRequest request) {
        return ApiResponse.success("Room updated", roomService.update(id, request));
    }

    @PatchMapping("/{id}/room-type")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<RoomDetailResponse> assignRoomType(@PathVariable Long id,
            @Valid @RequestBody UpdateRoomTypeAssignmentRequest request) {
        return ApiResponse.success("Room type updated", roomService.assignRoomType(id, request.getRoomTypeId()));
    }

    @PatchMapping("/{id}/active")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<RoomDetailResponse> updateActive(@PathVariable Long id,
            @Valid @RequestBody UpdateRoomActiveRequest request) {
        return ApiResponse.success("Room active status updated", roomService.updateActive(id, request.getActive()));
    }

    @PatchMapping("/{id}/status")
    public ApiResponse<RoomDetailResponse> updateStatus(@PathVariable Long id,
            @Valid @RequestBody UpdateRoomStatusRequest request) {
        return ApiResponse.success("Room status updated", roomService.updateStatus(id, request.getStatus(), request.getReason()));
    }

    @GetMapping("/{id}/status-history")
    public ApiResponse<List<RoomStatusHistoryResponse>> getStatusHistory(@PathVariable Long id) {
        return ApiResponse.success(roomService.getStatusHistory(id));
    }
}
