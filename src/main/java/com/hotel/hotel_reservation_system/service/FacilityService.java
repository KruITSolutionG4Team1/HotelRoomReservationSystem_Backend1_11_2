package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.facility.CreateFacilityRequest;
import com.hotel.hotel_reservation_system.dto.request.facility.UpdateFacilityRequest;
import com.hotel.hotel_reservation_system.dto.response.facility.FacilityResponse;

import java.util.List;

public interface FacilityService {

    FacilityResponse create(CreateFacilityRequest request);

    List<FacilityResponse> findAll(Boolean active, String keyword);

    FacilityResponse findById(Long id);

    FacilityResponse update(Long id, UpdateFacilityRequest request);

    FacilityResponse updateActive(Long id, boolean active);
}
