package com.hotel.hotel_reservation_system.dto.request.housekeeping;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class CreateCleaningTaskRequest {

    @NotNull(message = "roomId is required")
    private Long roomId;

    @Size(max = 2000, message = "Task description must not exceed 2000 characters")
    private String taskDescription;

    private Long assignedToUserId;
}
