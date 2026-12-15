package com.hotel.hotel_reservation_system.mapper;

import com.hotel.hotel_reservation_system.dto.request.facility.CreateFacilityRequest;
import com.hotel.hotel_reservation_system.dto.request.facility.UpdateFacilityRequest;
import com.hotel.hotel_reservation_system.dto.response.facility.FacilityResponse;
import com.hotel.hotel_reservation_system.model.Facility;
import org.springframework.stereotype.Component;

@Component
public class FacilityMapper {

    public Facility toEntity(CreateFacilityRequest request) {
        Facility facility = new Facility();
        apply(facility, request.getName(), request.getDescription(), request.getIcon());
        facility.setActive(request.getActive() == null || request.getActive());
        return facility;
    }

    public void updateEntity(Facility facility, UpdateFacilityRequest request) {
        apply(facility, request.getName(), request.getDescription(), request.getIcon());
    }

    public FacilityResponse toResponse(Facility facility) {
        return FacilityResponse.builder()
                .id(facility.getId())
                .name(facility.getName())
                .description(facility.getDescription())
                .icon(facility.getIcon())
                .active(facility.isActive())
                .createdAt(facility.getCreatedAt())
                .build();
    }

    private void apply(Facility facility, String name, String description, String icon) {
        facility.setName(name.trim());
        facility.setDescription(description);
        facility.setIcon(icon);
    }
}
