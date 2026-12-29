package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.request.housekeeping.AssignCleaningTaskRequest;
import com.hotel.hotel_reservation_system.dto.request.housekeeping.CreateCleaningTaskRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.housekeeping.CleaningTaskResponse;
import com.hotel.hotel_reservation_system.dto.response.housekeeping.RoomToCleanResponse;
import com.hotel.hotel_reservation_system.enums.CleaningTaskStatus;
import com.hotel.hotel_reservation_system.enums.RoomStatus;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ForbiddenException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.model.CleaningTask;
import com.hotel.hotel_reservation_system.model.Room;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.CleaningTaskRepository;
import com.hotel.hotel_reservation_system.repository.RoomRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CurrentUserProvider;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.service.CleaningTaskService;
import com.hotel.hotel_reservation_system.service.RoomService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CleaningTaskServiceImpl implements CleaningTaskService {

    private static final EnumSet<CleaningTaskStatus> OPEN_STATUSES = EnumSet.of(
            CleaningTaskStatus.PENDING,
            CleaningTaskStatus.ASSIGNED,
            CleaningTaskStatus.IN_PROGRESS
    );

    private final CleaningTaskRepository cleaningTaskRepository;
    private final RoomRepository roomRepository;
    private final UserRepository userRepository;
    private final CurrentUserProvider currentUserProvider;
    private final RoomService roomService;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<CleaningTaskResponse> getTasks(
            CleaningTaskStatus status,
            Long assignedToUserId,
            Long roomId,
            Pageable pageable
    ) {
        Specification<CleaningTask> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (assignedToUserId != null) {
                predicates.add(cb.equal(root.get("assignedTo").get("id"), assignedToUserId));
            }
            if (roomId != null) {
                predicates.add(cb.equal(root.get("room").get("id"), roomId));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Page<CleaningTask> page = cleaningTaskRepository.findAll(spec, withDefaultSort(pageable));
        return PageResponse.from(page, this::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public CleaningTaskResponse getTask(Long taskId) {
        return toResponse(requireTask(taskId));
    }

    @Override
    @Transactional
    public CleaningTaskResponse create(CreateCleaningTaskRequest request) {
        requireTaskManager();
        Room room = roomRepository.findByIdForUpdate(request.getRoomId())
                .orElseThrow(() -> new ResourceNotFoundException("Room not found"));
        if (room.getStatus() != RoomStatus.DIRTY) {
            throw new ConflictException("Cleaning tasks can only be created for DIRTY rooms");
        }
        if (cleaningTaskRepository.existsByRoomIdAndStatusIn(room.getId(), OPEN_STATUSES)) {
            throw new ConflictException("An open cleaning task already exists for this room");
        }

        CleaningTask task = new CleaningTask();
        task.setRoom(room);
        task.setTaskDescription(normalize(request.getTaskDescription()));
        task.setCreatedBy(currentUser());
        if (request.getAssignedToUserId() != null) {
            User assignee = requireHousekeepingStaff(request.getAssignedToUserId());
            task.setAssignedTo(assignee);
            task.setAssignedAt(now());
            task.setStatus(CleaningTaskStatus.ASSIGNED);
        }
        return toResponse(cleaningTaskRepository.save(task));
    }

    @Override
    @Transactional
    public CleaningTaskResponse assign(Long taskId, AssignCleaningTaskRequest request) {
        requireTaskManager();
        CleaningTask task = requireTaskForUpdate(taskId);
        if (task.getStatus() != CleaningTaskStatus.PENDING && task.getStatus() != CleaningTaskStatus.ASSIGNED) {
            throw new ConflictException("Only open tasks can be assigned");
        }
        User assignee = requireHousekeepingStaff(request.getStaffUserId());
        task.setAssignedTo(assignee);
        task.setAssignedAt(now());
        task.setStatus(CleaningTaskStatus.ASSIGNED);
        return toResponse(cleaningTaskRepository.save(task));
    }

    @Override
    @Transactional
    public CleaningTaskResponse start(Long taskId) {
        requireHousekeepingAccess();
        CleaningTask task = requireTaskForUpdate(taskId);
        if (task.getStatus() != CleaningTaskStatus.ASSIGNED) {
            throw new ConflictException("Task must be assigned before it can be started");
        }
        requireTaskWorker(task);
        task.setStatus(CleaningTaskStatus.IN_PROGRESS);
        task.setStartedBy(currentUser());
        task.setStartedAt(now());
        CleaningTask saved = cleaningTaskRepository.save(task);
        if (saved.getRoom().getStatus() == RoomStatus.DIRTY) {
            roomService.updateStatus(saved.getRoom().getId(), RoomStatus.CLEANING,
                    "Cleaning task #" + saved.getId() + " started");
        }
        return toResponse(saved);
    }

    @Override
    @Transactional
    public CleaningTaskResponse complete(Long taskId) {
        requireHousekeepingAccess();
        CleaningTask task = requireTaskForUpdate(taskId);
        if (task.getStatus() != CleaningTaskStatus.IN_PROGRESS) {
            throw new ConflictException("Task must be in progress before it can be completed");
        }
        requireTaskWorker(task);
        task.setStatus(CleaningTaskStatus.COMPLETED);
        task.setCompletedBy(currentUser());
        task.setCompletedAt(now());
        CleaningTask saved = cleaningTaskRepository.save(task);
        if (saved.getRoom().getStatus() == RoomStatus.CLEANING) {
            roomService.updateStatus(saved.getRoom().getId(), RoomStatus.READY,
                    "Cleaning task #" + saved.getId() + " completed");
        }
        return toResponse(saved);
    }

    @Override
    @Transactional
    public CleaningTaskResponse cancel(Long taskId) {
        requireTaskManager();
        CleaningTask task = requireTaskForUpdate(taskId);
        if (task.getStatus() == CleaningTaskStatus.COMPLETED || task.getStatus() == CleaningTaskStatus.CANCELED) {
            throw new ConflictException("Task is already " + task.getStatus());
        }
        task.setStatus(CleaningTaskStatus.CANCELED);
        return toResponse(cleaningTaskRepository.save(task));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<RoomToCleanResponse> getRoomsToClean(Pageable pageable) {
        Specification<Room> spec = (root, query, cb) ->
                cb.and(cb.equal(root.get("status"), RoomStatus.DIRTY), cb.isTrue(root.get("active")));
        Page<Room> rooms = roomRepository.findAll(spec, withDefaultSort(pageable, "roomNumber"));

        List<Long> roomIds = rooms.getContent().stream().map(Room::getId).toList();
        Map<Long, CleaningTask> openTaskByRoomId = roomIds.isEmpty()
                ? Map.of()
                : cleaningTaskRepository.findOpenTasksByRoomIds(roomIds, OPEN_STATUSES).stream()
                        .collect(Collectors.toMap(t -> t.getRoom().getId(), Function.identity(), (a, b) -> a));

        return PageResponse.from(rooms, room -> {
            CleaningTask openTask = openTaskByRoomId.get(room.getId());
            return RoomToCleanResponse.builder()
                    .roomId(room.getId())
                    .roomNumber(room.getRoomNumber())
                    .roomTypeId(room.getRoomType().getId())
                    .roomTypeName(room.getRoomType().getName())
                    .roomStatus(room.getStatus())
                    .openTaskId(openTask != null ? openTask.getId() : null)
                    .openTaskStatus(openTask != null ? openTask.getStatus() : null)
                    .assignedToUserId(openTask != null && openTask.getAssignedTo() != null
                            ? openTask.getAssignedTo().getId() : null)
                    .assignedToName(openTask != null && openTask.getAssignedTo() != null
                            ? openTask.getAssignedTo().getFullName() : null)
                    .build();
        });
    }

    @Override
    @Transactional
    public void ensureTaskForDirtyRoom(Room room, User actor) {
        if (room.getStatus() != RoomStatus.DIRTY) {
            return;
        }
        if (cleaningTaskRepository.existsByRoomIdAndStatusIn(room.getId(), OPEN_STATUSES)) {
            return;
        }
        CleaningTask task = new CleaningTask();
        task.setRoom(room);
        task.setTaskDescription("Cleaning required after guest check-out");
        task.setCreatedBy(actor);
        cleaningTaskRepository.save(task);
    }

    private CleaningTask requireTask(Long taskId) {
        return cleaningTaskRepository.findById(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Cleaning task not found"));
    }

    private CleaningTask requireTaskForUpdate(Long taskId) {
        return cleaningTaskRepository.findByIdForUpdate(taskId)
                .orElseThrow(() -> new ResourceNotFoundException("Cleaning task not found"));
    }

    private User requireHousekeepingStaff(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
        if (!user.isActive() || user.getRole() != UserRole.STAFF || user.getStaffDuty() != StaffDuty.HOUSEKEEPING) {
            throw new BadRequestException("User must be an active housekeeping staff member");
        }
        return user;
    }

    private void requireTaskManager() {
        CustomUserDetails principal = currentUserProvider.requirePrincipal();
        UserRole role = principal.getRole();
        if (role == UserRole.ADMIN || role == UserRole.SUPER_ADMIN) {
            return;
        }
        if (role == UserRole.STAFF && principal.getDuty() == StaffDuty.FRONT_DESK) {
            return;
        }
        throw new ForbiddenException("Front desk or admin access required");
    }

    private void requireHousekeepingAccess() {
        CustomUserDetails principal = currentUserProvider.requirePrincipal();
        UserRole role = principal.getRole();
        if (role == UserRole.ADMIN || role == UserRole.SUPER_ADMIN) {
            return;
        }
        if (role == UserRole.STAFF && principal.getDuty() == StaffDuty.HOUSEKEEPING) {
            return;
        }
        throw new ForbiddenException("Housekeeping or admin access required");
    }

    private void requireTaskWorker(CleaningTask task) {
        CustomUserDetails principal = currentUserProvider.requirePrincipal();
        if (task.getAssignedTo() != null && task.getAssignedTo().getId().equals(principal.getId())) {
            return;
        }
        if (principal.getRole() == UserRole.ADMIN || principal.getRole() == UserRole.SUPER_ADMIN) {
            return;
        }
        throw new ConflictException("Task is not assigned to you");
    }

    private User currentUser() {
        return userRepository.findById(currentUserProvider.requirePrincipal().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));
    }

    private CleaningTaskResponse toResponse(CleaningTask task) {
        return CleaningTaskResponse.builder()
                .id(task.getId())
                .roomId(task.getRoom().getId())
                .roomNumber(task.getRoom().getRoomNumber())
                .roomStatus(task.getRoom().getStatus())
                .taskDescription(task.getTaskDescription())
                .status(task.getStatus())
                .assignedToUserId(task.getAssignedTo() != null ? task.getAssignedTo().getId() : null)
                .assignedToName(task.getAssignedTo() != null ? task.getAssignedTo().getFullName() : null)
                .createdByUserId(task.getCreatedBy() != null ? task.getCreatedBy().getId() : null)
                .startedByUserId(task.getStartedBy() != null ? task.getStartedBy().getId() : null)
                .completedByUserId(task.getCompletedBy() != null ? task.getCompletedBy().getId() : null)
                .assignedAt(task.getAssignedAt())
                .startedAt(task.getStartedAt())
                .completedAt(task.getCompletedAt())
                .createdAt(task.getCreatedAt())
                .updatedAt(task.getUpdatedAt())
                .build();
    }

    private String normalize(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private LocalDateTime now() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }

    private Pageable withDefaultSort(Pageable pageable) {
        return withDefaultSort(pageable, "updatedAt");
    }

    private Pageable withDefaultSort(Pageable pageable, String defaultProperty) {
        if (pageable.getSort().isSorted()) {
            return pageable;
        }
        return PageRequest.of(
                pageable.getPageNumber(),
                pageable.getPageSize(),
                Sort.by(Sort.Direction.DESC, defaultProperty)
        );
    }
}
