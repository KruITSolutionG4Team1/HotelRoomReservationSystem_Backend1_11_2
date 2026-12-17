package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.service_request.CreateServiceRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.service_request.ServiceRequestResponse;
import com.hotel.hotel_reservation_system.enums.ServiceRequestStatus;
import org.springframework.data.domain.Pageable;

public interface ServiceRequestService {
    ServiceRequestResponse createMyRequest(CreateServiceRequest request);

    PageResponse<ServiceRequestResponse> getMyRequests(ServiceRequestStatus status, Pageable pageable);

    ServiceRequestResponse getMyRequest(Long requestId);
}
