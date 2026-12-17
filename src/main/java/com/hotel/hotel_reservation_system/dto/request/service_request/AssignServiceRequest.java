package com.hotel.hotel_reservation_system.dto.request.service_request;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AssignServiceRequest {
    @NotNull(message = "assignedToUserId is required")
    private Long assignedToUserId;
}
