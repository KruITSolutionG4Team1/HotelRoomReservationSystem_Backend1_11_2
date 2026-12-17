package com.hotel.hotel_reservation_system.dto.request.service_request;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class CancelServiceRequest {
    @Size(max = 4000, message = "Resolution notes must be at most 4000 characters")
    private String resolutionNotes;
}
