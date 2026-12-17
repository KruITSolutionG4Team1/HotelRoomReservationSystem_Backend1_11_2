package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.service_request.AssignServiceRequest;
import com.hotel.hotel_reservation_system.dto.request.service_request.CancelServiceRequest;
import com.hotel.hotel_reservation_system.dto.request.service_request.CompleteServiceRequest;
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
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("isAuthenticated()")
@RequestMapping("/api/v1/staff/service-requests")
@RequiredArgsConstructor
@Tag(name = "Staff Service Requests", description = "Staff service-request processing endpoints")
public class StaffServiceRequestController {

    private static final String OPERATIONAL_STAFF =
            "hasAnyRole('ADMIN','SUPER_ADMIN') or (hasRole('STAFF') and hasAnyAuthority('DUTY_FRONT_DESK','DUTY_HOUSEKEEPING'))";

    private final ServiceRequestService serviceRequestService;

    @Operation(summary = "List service requests for staff")
    @GetMapping
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<PageResponse<ServiceRequestResponse>> list(
            @RequestParam(required = false) ServiceRequestStatus status,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Long assignedToUserId,
            @RequestParam(required = false) Long reservationId,
            Pageable pageable
    ) {
        return ApiResponse.success(serviceRequestService.getRequests(status, category, assignedToUserId, reservationId, pageable));
    }

    @Operation(summary = "Get a service request for staff")
    @GetMapping("/{requestId}")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<ServiceRequestResponse> get(@PathVariable Long requestId) {
        return ApiResponse.success(serviceRequestService.getRequest(requestId));
    }

    @Operation(summary = "Assign a service request")
    @PatchMapping("/{requestId}/assign")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<ServiceRequestResponse> assign(@PathVariable Long requestId,
                                                      @Valid @RequestBody AssignServiceRequest request) {
        return ApiResponse.success("Service request assigned", serviceRequestService.assign(requestId, request));
    }

    @Operation(summary = "Acknowledge a service request")
    @PostMapping("/{requestId}/acknowledge")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<ServiceRequestResponse> acknowledge(@PathVariable Long requestId) {
        return ApiResponse.success("Service request acknowledged", serviceRequestService.acknowledge(requestId));
    }

    @Operation(summary = "Start a service request")
    @PostMapping("/{requestId}/start")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<ServiceRequestResponse> start(@PathVariable Long requestId) {
        return ApiResponse.success("Service request started", serviceRequestService.start(requestId));
    }

    @Operation(summary = "Complete a service request")
    @PostMapping("/{requestId}/complete")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<ServiceRequestResponse> complete(@PathVariable Long requestId,
                                                        @Valid @RequestBody CompleteServiceRequest request) {
        return ApiResponse.success("Service request completed", serviceRequestService.complete(requestId, request));
    }

    @Operation(summary = "Cancel a service request")
    @PostMapping("/{requestId}/cancel")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<ServiceRequestResponse> cancel(@PathVariable Long requestId,
                                                      @Valid @RequestBody(required = false) CancelServiceRequest request) {
        return ApiResponse.success("Service request canceled", serviceRequestService.cancel(requestId, request));
    }
}
