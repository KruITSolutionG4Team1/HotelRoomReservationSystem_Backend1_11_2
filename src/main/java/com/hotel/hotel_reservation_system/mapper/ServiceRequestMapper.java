package com.hotel.hotel_reservation_system.mapper;

import com.hotel.hotel_reservation_system.dto.response.service_request.ServiceRequestResponse;
import com.hotel.hotel_reservation_system.model.ServiceRequest;
import org.springframework.stereotype.Component;

@Component
public class ServiceRequestMapper {
    public ServiceRequestResponse toResponse(ServiceRequest request) {
        return ServiceRequestResponse.builder()
                .id(request.getId())
                .reservationId(request.getReservation() == null ? null : request.getReservation().getId())
                .bookingReference(request.getReservation() == null ? null : request.getReservation().getBookingReference())
                .category(request.getCategory())
                .title(request.getTitle())
                .description(request.getDescription())
                .status(request.getStatus())
                .assignedToUserId(request.getAssignedTo() == null ? null : request.getAssignedTo().getId())
                .assignedToName(request.getAssignedTo() == null ? null : request.getAssignedTo().getFullName())
                .resolutionNotes(request.getResolutionNotes())
                .createdAt(request.getCreatedAt())
                .updatedAt(request.getUpdatedAt())
                .resolvedAt(request.getResolvedAt())
                .build();
    }
}
