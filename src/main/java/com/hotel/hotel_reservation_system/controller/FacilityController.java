package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.facility.CreateFacilityRequest;
import com.hotel.hotel_reservation_system.dto.request.facility.UpdateFacilityActiveRequest;
import com.hotel.hotel_reservation_system.dto.request.facility.UpdateFacilityRequest;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.facility.FacilityResponse;
import com.hotel.hotel_reservation_system.service.FacilityService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/facilities")
@RequiredArgsConstructor
public class FacilityController {

    private final FacilityService facilityService;

    @GetMapping
    public ApiResponse<List<FacilityResponse>> findAll(
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String keyword) {
        return ApiResponse.success(facilityService.findAll(active, keyword));
    }

    @GetMapping("/{id}")
    public ApiResponse<FacilityResponse> findById(@PathVariable Long id) {
        return ApiResponse.success(facilityService.findById(id));
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<FacilityResponse>> create(@Valid @RequestBody CreateFacilityRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Facility created", facilityService.create(request)));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<FacilityResponse> update(@PathVariable Long id, @Valid @RequestBody UpdateFacilityRequest request) {
        return ApiResponse.success("Facility updated", facilityService.update(id, request));
    }

    @PatchMapping("/{id}/active")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<FacilityResponse> updateActive(@PathVariable Long id,
            @Valid @RequestBody UpdateFacilityActiveRequest request) {
        return ApiResponse.success("Facility status updated", facilityService.updateActive(id, request.getActive()));
    }
}
