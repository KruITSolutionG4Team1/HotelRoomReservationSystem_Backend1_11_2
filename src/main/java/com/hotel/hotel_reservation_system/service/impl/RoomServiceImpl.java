package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.request.room.CreateRoomRequest;
import com.hotel.hotel_reservation_system.dto.request.room.RoomSearchRequest;
import com.hotel.hotel_reservation_system.dto.request.room.UpdateRoomRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.room.AvailableRoomResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomDetailResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomStatusHistoryResponse;
import com.hotel.hotel_reservation_system.enums.RoomStatus;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ForbiddenException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.mapper.RoomMapper;
import com.hotel.hotel_reservation_system.model.Room;
import com.hotel.hotel_reservation_system.model.RoomStatusHistory;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.repository.RoomRepository;
import com.hotel.hotel_reservation_system.repository.RoomStatusHistoryRepository;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
import com.hotel.hotel_reservation_system.repository.StayRepository;
import com.hotel.hotel_reservation_system.repository.RoomInventoryProjection;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CurrentUserProvider;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.service.RoomService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RoomServiceImpl implements RoomService {

    private static final Map<RoomStatus, Set<RoomStatus>> ALLOWED_TRANSITIONS = new EnumMap<>(RoomStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(RoomStatus.READY, EnumSet.of(RoomStatus.OCCUPIED, RoomStatus.DIRTY, RoomStatus.CLEANING, RoomStatus.MAINTENANCE));
        ALLOWED_TRANSITIONS.put(RoomStatus.OCCUPIED, EnumSet.of(RoomStatus.DIRTY, RoomStatus.CLEANING, RoomStatus.MAINTENANCE));
        ALLOWED_TRANSITIONS.put(RoomStatus.DIRTY, EnumSet.of(RoomStatus.CLEANING, RoomStatus.MAINTENANCE));
        ALLOWED_TRANSITIONS.put(RoomStatus.CLEANING, EnumSet.of(RoomStatus.READY, RoomStatus.DIRTY, RoomStatus.MAINTENANCE));
        ALLOWED_TRANSITIONS.put(RoomStatus.MAINTENANCE, EnumSet.of(RoomStatus.READY, RoomStatus.DIRTY, RoomStatus.CLEANING));
    }

    private static final Map<StaffDuty, Set<RoomStatus>> DUTY_ALLOWED_STATUSES = new EnumMap<>(StaffDuty.class);

    static {
        DUTY_ALLOWED_STATUSES.put(StaffDuty.FRONT_DESK,
                EnumSet.of(RoomStatus.OCCUPIED, RoomStatus.DIRTY, RoomStatus.MAINTENANCE));
        DUTY_ALLOWED_STATUSES.put(StaffDuty.HOUSEKEEPING,
                EnumSet.of(RoomStatus.DIRTY, RoomStatus.CLEANING, RoomStatus.READY, RoomStatus.MAINTENANCE));
    }

    private final RoomRepository roomRepository;
    private final RoomTypeRepository roomTypeRepository;
    private final RoomStatusHistoryRepository roomStatusHistoryRepository;
    private final RoomMapper roomMapper;
    private final CurrentUserProvider currentUserProvider;
    private final UserRepository userRepository;
    private final StayRepository stayRepository;

    @Override
    @Transactional
    public RoomDetailResponse create(CreateRoomRequest request) {
        String roomNumber = request.getRoomNumber().trim();
        if (roomRepository.existsByRoomNumberIgnoreCase(roomNumber)) {
            throw new ConflictException("Room number already exists");
        }

        RoomType roomType = getRoomType(request.getRoomTypeId());
        if (!roomType.isActive()) {
            throw new BadRequestException("Room type is not active");
        }

        Room room = roomMapper.toEntity(request, roomType);
        room.setRoomNumber(roomNumber);
        return roomMapper.toRoomDetailResponse(roomRepository.save(room));
    }

    @Override
    public PageResponse<RoomResponse> findAll(RoomSearchRequest request) {
        Page<Room> page = roomRepository.findAll(buildSpecification(request), request.toPageable());
        return PageResponse.from(page, roomMapper::toRoomResponse);
    }

    @Override
    public RoomDetailResponse findById(Long id) {
        return roomMapper.toRoomDetailResponse(getEntity(id));
    }

    @Override
    @Transactional
    public RoomDetailResponse update(Long id, UpdateRoomRequest request) {
        Room room = getEntity(id);
        String roomNumber = request.getRoomNumber().trim();
        if (roomRepository.existsByRoomNumberIgnoreCaseAndIdNot(roomNumber, id)) {
            throw new ConflictException("Room number already exists");
        }
        roomMapper.updateEntity(room, request);
        room.setRoomNumber(roomNumber);
        return roomMapper.toRoomDetailResponse(room);
    }

    @Override
    @Transactional
    public RoomDetailResponse assignRoomType(Long id, Long roomTypeId) {
        Room room = getEntity(id);
        RoomType roomType = getRoomType(roomTypeId);
        if (!roomType.isActive()) {
            throw new BadRequestException("Room type is not active");
        }
        room.setRoomType(roomType);
        return roomMapper.toRoomDetailResponse(room);
    }

    @Override
    @Transactional
    public RoomDetailResponse updateActive(Long id, boolean active) {
        Room room = getEntity(id);
        if (!active && room.getStatus() == RoomStatus.OCCUPIED) {
            throw new ConflictException("Cannot deactivate an occupied room");
        }
        room.setActive(active);
        return roomMapper.toRoomDetailResponse(room);
    }

    @Override
    @Transactional
    public RoomDetailResponse updateStatus(Long id, RoomStatus status, String reason) {
        if (status == null) {
            throw new BadRequestException("Room status is required");
        }

        CustomUserDetails principal = currentUserProvider.requirePrincipal();
        if (principal.getRole() == UserRole.STAFF) {
            Set<RoomStatus> permitted = DUTY_ALLOWED_STATUSES.getOrDefault(principal.getDuty(), Set.of());
            if (!permitted.contains(status)) {
                throw new ForbiddenException("Your duty is not permitted to set room status " + status);
            }
        }

        Room room = getEntity(id);
        if (!room.isActive()) {
            throw new ConflictException("Cannot change status of an inactive room");
        }
        RoomStatus currentStatus = room.getStatus();
        if (currentStatus == status) {
            throw new ConflictException("Room is already in status " + status);
        }
        if (currentStatus == RoomStatus.MAINTENANCE && status != RoomStatus.MAINTENANCE
                && principal.getRole() == UserRole.STAFF) {
            throw new ForbiddenException("Only admins can release a room from maintenance");
        }
        if (stayRepository.existsByRoomIdAndActualCheckOutIsNull(room.getId())) {
            throw new ConflictException(
                    "Room has an active stay; status changes are managed by check-in and check-out");
        }

        Set<RoomStatus> allowed = ALLOWED_TRANSITIONS.getOrDefault(currentStatus, Set.of());
        if (!allowed.contains(status)) {
            throw new ConflictException("Cannot change room status from " + currentStatus + " to " + status);
        }

        if (status == RoomStatus.OCCUPIED && currentStatus != RoomStatus.READY) {
            throw new ConflictException("Room must be READY before it can be assigned for check-in");
        }

        room.setStatus(status);

        RoomStatusHistory history = new RoomStatusHistory();
        history.setRoom(room);
        history.setPreviousStatus(currentStatus);
        history.setNewStatus(status);
        history.setReason(StringUtils.hasText(reason) ? reason.trim() : null);
        history.setChangedBy(userRepository.getReferenceById(principal.getId()));
        roomStatusHistoryRepository.save(history);

        return roomMapper.toRoomDetailResponse(room);
    }

    @Override
    public List<RoomStatusHistoryResponse> getStatusHistory(Long id) {
        getEntity(id);
        return roomStatusHistoryRepository.findByRoomIdOrderByCreatedAtDesc(id).stream()
                .map(roomMapper::toStatusHistoryResponse)
                .toList();
    }

    @Override
    public List<AvailableRoomResponse> getInventory(Long roomTypeId, RoomStatus status) {
        if (roomTypeId != null) {
            getRoomType(roomTypeId);
        }
        return roomRepository.findInventory(roomTypeId).stream()
                .filter(projection -> roomTypeId != null || Boolean.TRUE.equals(projection.getRoomTypeActive()))
                .filter(projection -> status == null || countForStatus(projection, status) > 0)
                .map(roomMapper::toInventoryResponse)
                .toList();
    }

    private long countForStatus(RoomInventoryProjection projection, RoomStatus status) {
        Long count = switch (status) {
            case READY -> projection.getReadyRooms();
            case OCCUPIED -> projection.getOccupiedRooms();
            case DIRTY -> projection.getDirtyRooms();
            case CLEANING -> projection.getCleaningRooms();
            case MAINTENANCE -> projection.getMaintenanceRooms();
        };
        return count == null ? 0L : count;
    }

    private Room getEntity(Long id) {
        return roomRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found with id: " + id));
    }

    private RoomType getRoomType(Long id) {
        return roomTypeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Room type not found with id: " + id));
    }

    private Specification<Room> buildSpecification(RoomSearchRequest request) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (StringUtils.hasText(request.getRoomNumber())) {
                String like = "%" + request.getRoomNumber().trim().toLowerCase() + "%";
                predicates.add(criteriaBuilder.like(criteriaBuilder.lower(root.get("roomNumber")), like));
            }
            if (request.getRoomTypeId() != null) {
                predicates.add(criteriaBuilder.equal(root.get("roomType").get("id"), request.getRoomTypeId()));
            }
            if (request.getStatus() != null) {
                predicates.add(criteriaBuilder.equal(root.get("status"), request.getStatus()));
            }
            if (request.getActive() != null) {
                predicates.add(criteriaBuilder.equal(root.get("active"), request.getActive()));
            }
            if (request.getFloorNumber() != null) {
                predicates.add(criteriaBuilder.equal(root.get("floorNumber"), request.getFloorNumber()));
            }
            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }
}
