package com.hotel.hotel_reservation_system.dto.request.housekeeping;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class AssignCleaningTaskRequest {

    @NotNull(message = "staffUserId is required")
    private Long staffUserId;
}
