package com.hotel.hotel_reservation_system.dto.response.service_request;

import com.hotel.hotel_reservation_system.enums.ServiceRequestStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ServiceRequestResponse {
    private Long id;
    private Long reservationId;
    private String bookingReference;
    private String category;
    private String title;
    private String description;
    private ServiceRequestStatus status;
    private Long assignedToUserId;
    private String assignedToName;
    private String resolutionNotes;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime resolvedAt;
}
