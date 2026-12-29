package com.hotel.hotel_reservation_system.dto.response.housekeeping;

import com.hotel.hotel_reservation_system.enums.CleaningTaskStatus;
import com.hotel.hotel_reservation_system.enums.RoomStatus;
import lombok.Builder;
import lombok.Getter;

import java.time.LocalDateTime;

@Getter
@Builder
public class CleaningTaskResponse {

    private Long id;
    private Long roomId;
    private String roomNumber;
    private RoomStatus roomStatus;
    private String taskDescription;
    private CleaningTaskStatus status;
    private Long assignedToUserId;
    private String assignedToName;
    private Long createdByUserId;
    private Long startedByUserId;
    private Long completedByUserId;
    private LocalDateTime assignedAt;
    private LocalDateTime startedAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
