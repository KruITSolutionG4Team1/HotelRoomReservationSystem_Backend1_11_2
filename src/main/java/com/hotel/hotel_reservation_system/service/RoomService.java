package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.room.CreateRoomRequest;
import com.hotel.hotel_reservation_system.dto.request.room.RoomSearchRequest;
import com.hotel.hotel_reservation_system.dto.request.room.UpdateRoomRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.room.AvailableRoomResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomDetailResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomStatusHistoryResponse;
import com.hotel.hotel_reservation_system.enums.RoomStatus;

import java.util.List;

public interface RoomService {

    RoomDetailResponse create(CreateRoomRequest request);

    PageResponse<RoomResponse> findAll(RoomSearchRequest request);

    RoomDetailResponse findById(Long id);

    RoomDetailResponse update(Long id, UpdateRoomRequest request);

    RoomDetailResponse assignRoomType(Long id, Long roomTypeId);

    RoomDetailResponse updateActive(Long id, boolean active);

    RoomDetailResponse updateStatus(Long id, RoomStatus status, String reason);

    List<RoomStatusHistoryResponse> getStatusHistory(Long id);

    List<AvailableRoomResponse> getInventory(Long roomTypeId, RoomStatus status);
}
