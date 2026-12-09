package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.room.CreateRoomTypeRequest;
import com.hotel.hotel_reservation_system.dto.request.room.RoomTypeImageRequest;
import com.hotel.hotel_reservation_system.dto.request.room.RoomTypeSearchRequest;
import com.hotel.hotel_reservation_system.dto.request.room.UpdateRoomTypeFacilitiesRequest;
import com.hotel.hotel_reservation_system.dto.request.room.UpdateRoomTypeRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomTypeImageResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomTypeResponse;

public interface RoomTypeService {

    RoomTypeResponse create(CreateRoomTypeRequest request);

    PageResponse<RoomTypeResponse> findAll(RoomTypeSearchRequest request);

    RoomTypeResponse findById(Long id);

    RoomTypeResponse update(Long id, UpdateRoomTypeRequest request);

    RoomTypeResponse updateActive(Long id, boolean active);

    RoomTypeResponse updateFacilities(Long id, UpdateRoomTypeFacilitiesRequest request);

    RoomTypeImageResponse addImage(Long roomTypeId, RoomTypeImageRequest request);

    RoomTypeImageResponse updateImage(Long roomTypeId, Long imageId, RoomTypeImageRequest request);

    void deleteImage(Long roomTypeId, Long imageId);
}
