package com.hotel.hotel_reservation_system.mapper;

import com.hotel.hotel_reservation_system.dto.request.room.CreateRoomRequest;
import com.hotel.hotel_reservation_system.dto.request.room.CreateRoomTypeRequest;
import com.hotel.hotel_reservation_system.dto.request.room.RoomTypeImageRequest;
import com.hotel.hotel_reservation_system.dto.request.room.UpdateRoomRequest;
import com.hotel.hotel_reservation_system.dto.request.room.UpdateRoomTypeRequest;
import com.hotel.hotel_reservation_system.dto.response.room.RoomDetailResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomFacilityResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomTypeImageResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomTypeResponse;
import com.hotel.hotel_reservation_system.enums.RoomTypeCategory;
import com.hotel.hotel_reservation_system.model.Facility;
import com.hotel.hotel_reservation_system.model.Room;
import com.hotel.hotel_reservation_system.model.RoomPhoto;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.model.RoomTypeFacility;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@Component
public class RoomMapper {

    public RoomType toEntity(CreateRoomTypeRequest request) {
        RoomType roomType = new RoomType();
        apply(roomType, request.getName(), request.getCategory(), request.getDescription(),
                request.getBasePrice(), request.getMaxOccupancy(), request.getBedType(), request.getRoomSize());
        roomType.setActive(request.getActive() == null || request.getActive());
        return roomType;
    }

    public void updateEntity(RoomType roomType, UpdateRoomTypeRequest request) {
        apply(roomType, request.getName(), request.getCategory(), request.getDescription(),
                request.getBasePrice(), request.getMaxOccupancy(), request.getBedType(), request.getRoomSize());
    }

    public void applyImageRequest(RoomPhoto photo, RoomTypeImageRequest request) {
        photo.setImageUrl(request.getImageUrl().trim());
        photo.setCaption(request.getCaption());
        photo.setDisplayOrder(request.getDisplayOrder() == null ? 0 : request.getDisplayOrder());
        photo.setPrimary(Boolean.TRUE.equals(request.getPrimary()));
    }

    public RoomTypeResponse toResponse(RoomType roomType) {
        return RoomTypeResponse.builder()
                .id(roomType.getId())
                .name(roomType.getName())
                .category(roomType.getCategory())
                .description(roomType.getDescription())
                .basePrice(roomType.getBasePrice())
                .maxOccupancy(roomType.getMaxOccupancy())
                .bedType(roomType.getBedType())
                .roomSize(roomType.getRoomSize())
                .active(roomType.isActive())
                .facilities(toFacilityResponses(roomType))
                .images(toImageResponses(roomType))
                .createdAt(roomType.getCreatedAt())
                .updatedAt(roomType.getUpdatedAt())
                .build();
    }

    public RoomTypeImageResponse toImageResponse(RoomPhoto photo) {
        return RoomTypeImageResponse.builder()
                .id(photo.getId())
                .imageUrl(photo.getImageUrl())
                .caption(photo.getCaption())
                .displayOrder(photo.getDisplayOrder())
                .primary(photo.isPrimary())
                .createdAt(photo.getCreatedAt())
                .build();
    }

    public Room toEntity(CreateRoomRequest request, RoomType roomType) {
        Room room = new Room();
        room.setRoomType(roomType);
        room.setRoomNumber(request.getRoomNumber().trim());
        room.setFloorNumber(request.getFloorNumber());
        room.setNotes(request.getNotes());
        room.setActive(request.getActive() == null || request.getActive());
        return room;
    }

    public void updateEntity(Room room, UpdateRoomRequest request) {
        room.setRoomNumber(request.getRoomNumber().trim());
        room.setFloorNumber(request.getFloorNumber());
        room.setNotes(request.getNotes());
    }

    public RoomResponse toRoomResponse(Room room) {
        return RoomResponse.builder()
                .id(room.getId())
                .roomTypeId(room.getRoomType().getId())
                .roomTypeName(room.getRoomType().getName())
                .roomNumber(room.getRoomNumber())
                .floorNumber(room.getFloorNumber())
                .status(room.getStatus())
                .active(room.isActive())
                .notes(room.getNotes())
                .createdAt(room.getCreatedAt())
                .updatedAt(room.getUpdatedAt())
                .build();
    }

    public RoomDetailResponse toRoomDetailResponse(Room room) {
        return RoomDetailResponse.builder()
                .id(room.getId())
                .roomTypeId(room.getRoomType().getId())
                .roomTypeName(room.getRoomType().getName())
                .roomNumber(room.getRoomNumber())
                .floorNumber(room.getFloorNumber())
                .status(room.getStatus())
                .active(room.isActive())
                .notes(room.getNotes())
                .createdAt(room.getCreatedAt())
                .updatedAt(room.getUpdatedAt())
                .build();
    }

    public com.hotel.hotel_reservation_system.dto.response.room.RoomStatusHistoryResponse toStatusHistoryResponse(com.hotel.hotel_reservation_system.model.RoomStatusHistory history) {
        return com.hotel.hotel_reservation_system.dto.response.room.RoomStatusHistoryResponse.builder()
                .id(history.getId())
                .roomId(history.getRoom().getId())
                .previousStatus(history.getPreviousStatus())
                .newStatus(history.getNewStatus())
                .changedById(history.getChangedBy() != null ? history.getChangedBy().getId() : null)
                .changedByName(history.getChangedBy() != null ? history.getChangedBy().getFullName() : null)
                .reason(history.getReason())
                .createdAt(history.getCreatedAt())
                .build();
    }

    public com.hotel.hotel_reservation_system.dto.response.room.AvailableRoomResponse toInventoryResponse(com.hotel.hotel_reservation_system.repository.RoomInventoryProjection projection) {
        return com.hotel.hotel_reservation_system.dto.response.room.AvailableRoomResponse.builder()
                .roomTypeId(projection.getRoomTypeId())
                .roomTypeName(projection.getRoomTypeName())
                .roomTypeActive(Boolean.TRUE.equals(projection.getRoomTypeActive()))
                .totalRooms(value(projection.getTotalRooms()))
                .activeRooms(value(projection.getActiveRooms()))
                .inactiveRooms(value(projection.getInactiveRooms()))
                .bookableRooms(Boolean.TRUE.equals(projection.getRoomTypeActive()) ? value(projection.getActiveRooms()) : 0L)
                .readyRooms(value(projection.getReadyRooms()))
                .occupiedRooms(value(projection.getOccupiedRooms()))
                .dirtyRooms(value(projection.getDirtyRooms()))
                .cleaningRooms(value(projection.getCleaningRooms()))
                .maintenanceRooms(value(projection.getMaintenanceRooms()))
                .build();
    }

    private long value(Long value) {
        return value == null ? 0L : value;
    }

    private void apply(RoomType roomType, String name, RoomTypeCategory category,
                       String description, BigDecimal basePrice, Integer maxOccupancy, String bedType, BigDecimal roomSize) {
        roomType.setName(name.trim());
        roomType.setCategory(category);
        roomType.setDescription(description);
        roomType.setBasePrice(basePrice);
        roomType.setMaxOccupancy(maxOccupancy);
        roomType.setBedType(bedType);
        roomType.setRoomSize(roomSize);
    }

    private List<RoomFacilityResponse> toFacilityResponses(RoomType roomType) {
        return roomType.getRoomTypeFacilities().stream()
                .map(RoomTypeFacility::getFacility)
                .filter(Objects::nonNull)
                .map(this::toFacilityResponse)
                .sorted(Comparator.comparing(RoomFacilityResponse::getName, Comparator.nullsLast(String::compareToIgnoreCase)))
                .toList();
    }

    private RoomFacilityResponse toFacilityResponse(Facility facility) {
        return RoomFacilityResponse.builder()
                .id(facility.getId())
                .name(facility.getName())
                .icon(facility.getIcon())
                .build();
    }

    private List<RoomTypeImageResponse> toImageResponses(RoomType roomType) {
        return roomType.getPhotos().stream()
                .sorted(Comparator.comparing(RoomPhoto::getDisplayOrder, Comparator.nullsLast(Integer::compareTo))
                        .thenComparing(RoomPhoto::getId, Comparator.nullsLast(Long::compareTo)))
                .map(this::toImageResponse)
                .toList();
    }
}
