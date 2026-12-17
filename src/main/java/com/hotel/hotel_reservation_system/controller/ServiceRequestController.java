package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.service_request.CreateServiceRequest;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.service_request.ServiceRequestResponse;
import com.hotel.hotel_reservation_system.enums.ServiceRequestStatus;
import com.hotel.hotel_reservation_system.service.ServiceRequestService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/service-requests")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER')")
@Tag(name = "Customer Service Requests", description = "Customer-owned guest service request endpoints")
public class ServiceRequestController {

    private final ServiceRequestService serviceRequestService;

    @Operation(summary = "Create a guest service request")
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResponse<ServiceRequestResponse> create(@Valid @RequestBody CreateServiceRequest request) {
        return ApiResponse.success("Service request created", serviceRequestService.createMyRequest(request));
    }

    @Operation(summary = "List my service requests")
    @GetMapping
    public ApiResponse<PageResponse<ServiceRequestResponse>> getMyRequests(
            @RequestParam(required = false) ServiceRequestStatus status,
            @PageableDefault(size = 10) Pageable pageable
    ) {
        return ApiResponse.success(serviceRequestService.getMyRequests(status, pageable));
    }

    @Operation(summary = "Get my service request detail")
    @GetMapping("/{requestId}")
    public ApiResponse<ServiceRequestResponse> getMyRequest(@PathVariable Long requestId) {
        return ApiResponse.success(serviceRequestService.getMyRequest(requestId));
    }
}
