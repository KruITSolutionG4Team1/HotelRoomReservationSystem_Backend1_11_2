package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.housekeeping.AssignCleaningTaskRequest;
import com.hotel.hotel_reservation_system.dto.request.housekeeping.CreateCleaningTaskRequest;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.housekeeping.CleaningTaskResponse;
import com.hotel.hotel_reservation_system.dto.response.housekeeping.RoomToCleanResponse;
import com.hotel.hotel_reservation_system.enums.CleaningTaskStatus;
import com.hotel.hotel_reservation_system.service.CleaningTaskService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("isAuthenticated()")
@RequestMapping("/api/v1/housekeeping")
@RequiredArgsConstructor
@Tag(name = "Housekeeping", description = "Cleaning task and room-cleaning endpoints")
public class HousekeepingController {

    private static final String OPERATIONAL_STAFF =
            "hasAnyRole('ADMIN','SUPER_ADMIN') or (hasRole('STAFF') and hasAnyAuthority('DUTY_FRONT_DESK','DUTY_HOUSEKEEPING'))";
    private static final String HOUSEKEEPING_DUTY =
            "hasAnyRole('ADMIN','SUPER_ADMIN') or (hasRole('STAFF') and hasAuthority('DUTY_HOUSEKEEPING'))";
    private static final String TASK_MANAGERS =
            "hasAnyRole('ADMIN','SUPER_ADMIN') or (hasRole('STAFF') and hasAuthority('DUTY_FRONT_DESK'))";

    private final CleaningTaskService cleaningTaskService;

    @Operation(summary = "List cleaning tasks (filter by status, assignee, room; history via status=COMPLETED)")
    @GetMapping("/tasks")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<PageResponse<CleaningTaskResponse>> list(
            @RequestParam(required = false) CleaningTaskStatus status,
            @RequestParam(required = false) Long assignedToUserId,
            @RequestParam(required = false) Long roomId,
            Pageable pageable
    ) {
        return ApiResponse.success(cleaningTaskService.getTasks(status, assignedToUserId, roomId, pageable));
    }

    @Operation(summary = "Get cleaning task details")
    @GetMapping("/tasks/{taskId}")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<CleaningTaskResponse> get(@PathVariable Long taskId) {
        return ApiResponse.success(cleaningTaskService.getTask(taskId));
    }

    @Operation(summary = "Create a cleaning task for a DIRTY room")
    @PostMapping("/tasks")
    @PreAuthorize(TASK_MANAGERS)
    public ApiResponse<CleaningTaskResponse> create(@Valid @RequestBody CreateCleaningTaskRequest request) {
        return ApiResponse.success("Cleaning task created", cleaningTaskService.create(request));
    }

    @Operation(summary = "Assign a cleaning task to housekeeping staff")
    @PostMapping("/tasks/{taskId}/assign")
    @PreAuthorize(TASK_MANAGERS)
    public ApiResponse<CleaningTaskResponse> assign(
            @PathVariable Long taskId,
            @Valid @RequestBody AssignCleaningTaskRequest request
    ) {
        return ApiResponse.success("Cleaning task assigned", cleaningTaskService.assign(taskId, request));
    }

    @Operation(summary = "Start an assigned cleaning task")
    @PostMapping("/tasks/{taskId}/start")
    @PreAuthorize(HOUSEKEEPING_DUTY)
    public ApiResponse<CleaningTaskResponse> start(@PathVariable Long taskId) {
        return ApiResponse.success("Cleaning task started", cleaningTaskService.start(taskId));
    }

    @Operation(summary = "Record cleaning task completion")
    @PostMapping("/tasks/{taskId}/complete")
    @PreAuthorize(HOUSEKEEPING_DUTY)
    public ApiResponse<CleaningTaskResponse> complete(@PathVariable Long taskId) {
        return ApiResponse.success("Cleaning task completed", cleaningTaskService.complete(taskId));
    }

    @Operation(summary = "Cancel an open cleaning task")
    @PostMapping("/tasks/{taskId}/cancel")
    @PreAuthorize(TASK_MANAGERS)
    public ApiResponse<CleaningTaskResponse> cancel(@PathVariable Long taskId) {
        return ApiResponse.success("Cleaning task canceled", cleaningTaskService.cancel(taskId));
    }

    @Operation(summary = "Rooms requiring cleaning (DIRTY) with open-task info")
    @GetMapping("/rooms-to-clean")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<PageResponse<RoomToCleanResponse>> roomsToClean(Pageable pageable) {
        return ApiResponse.success(cleaningTaskService.getRoomsToClean(pageable));
    }
}
