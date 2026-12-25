package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.housekeeping.AssignCleaningTaskRequest;
import com.hotel.hotel_reservation_system.dto.request.housekeeping.CreateCleaningTaskRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.housekeeping.CleaningTaskResponse;
import com.hotel.hotel_reservation_system.dto.response.housekeeping.RoomToCleanResponse;
import com.hotel.hotel_reservation_system.enums.CleaningTaskStatus;
import com.hotel.hotel_reservation_system.model.Room;
import com.hotel.hotel_reservation_system.model.User;
import org.springframework.data.domain.Pageable;

public interface CleaningTaskService {

    PageResponse<CleaningTaskResponse> getTasks(
            CleaningTaskStatus status,
            Long assignedToUserId,
            Long roomId,
            Pageable pageable
    );

    CleaningTaskResponse getTask(Long taskId);

    CleaningTaskResponse create(CreateCleaningTaskRequest request);

    CleaningTaskResponse assign(Long taskId, AssignCleaningTaskRequest request);

    CleaningTaskResponse start(Long taskId);

    CleaningTaskResponse complete(Long taskId);

    CleaningTaskResponse cancel(Long taskId);

    PageResponse<RoomToCleanResponse> getRoomsToClean(Pageable pageable);

    void ensureTaskForDirtyRoom(Room room, User actor);
}
