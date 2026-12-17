package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.request.service_request.CreateServiceRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.service_request.ServiceRequestResponse;
import com.hotel.hotel_reservation_system.enums.NotificationType;
import com.hotel.hotel_reservation_system.enums.ServiceRequestStatus;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.mapper.ServiceRequestMapper;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.ServiceRequest;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.ServiceRequestRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CurrentUserProvider;
import com.hotel.hotel_reservation_system.service.NotificationService;
import com.hotel.hotel_reservation_system.service.ServiceRequestService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ServiceRequestServiceImpl implements ServiceRequestService {

    private static final Set<String> ALLOWED_CATEGORIES = Set.of(
            "EXTRA_TOWELS", "ROOM_CLEANING", "AMENITIES", "GENERAL_ASSISTANCE", "OTHER"
    );

    private final ServiceRequestRepository serviceRequestRepository;
    private final ReservationRepository reservationRepository;
    private final UserRepository userRepository;
    private final CurrentUserProvider currentUserProvider;
    private final NotificationService notificationService;
    private final ServiceRequestMapper serviceRequestMapper;

    @Override
    @Transactional
    public ServiceRequestResponse createMyRequest(CreateServiceRequest request) {
        User customer = getCurrentUser();
        Reservation reservation = null;
        if (request.getReservationId() != null) {
            reservation = reservationRepository.findById(request.getReservationId())
                    .filter(r -> r.getCustomer().getId().equals(customer.getId()))
                    .orElseThrow(() -> new ResourceNotFoundException("Reservation not found"));
        }

        String category = normalizeCategory(request.getCategory());
        if (!ALLOWED_CATEGORIES.contains(category)) {
            throw new BadRequestException("Unsupported service request category");
        }

        ServiceRequest entity = new ServiceRequest();
        entity.setCustomer(customer);
        entity.setReservation(reservation);
        entity.setCategory(category);
        entity.setTitle(request.getTitle().trim());
        entity.setDescription(request.getDescription() == null ? null : request.getDescription().trim());
        entity.setStatus(ServiceRequestStatus.REQUESTED);
        ServiceRequest saved = serviceRequestRepository.save(entity);
        notificationService.notifyUser(
                customer.getId(),
                NotificationType.SERVICE,
                "Service request received",
                "Your service request '" + saved.getTitle() + "' was received.",
                "SERVICE_REQUEST",
                saved.getId()
        );
        return serviceRequestMapper.toResponse(saved);
    }

    @Override
    public PageResponse<ServiceRequestResponse> getMyRequests(ServiceRequestStatus status, Pageable pageable) {
        Long customerId = currentUserId();
        Page<ServiceRequest> page = status == null
                ? serviceRequestRepository.findByCustomerIdOrderByCreatedAtDesc(customerId, pageable)
                : serviceRequestRepository.findByCustomerIdAndStatusOrderByCreatedAtDesc(customerId, status, pageable);
        return PageResponse.from(page, serviceRequestMapper::toResponse);
    }

    @Override
    public ServiceRequestResponse getMyRequest(Long requestId) {
        ServiceRequest request = serviceRequestRepository.findByIdAndCustomerId(requestId, currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Service request not found"));
        return serviceRequestMapper.toResponse(request);
    }

    private Long currentUserId() {
        return currentUserProvider.requirePrincipal().getId();
    }

    private User getCurrentUser() {
        return userRepository.findById(currentUserId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private String normalizeCategory(String category) {
        if (category == null || category.isBlank()) {
            throw new BadRequestException("Category is required");
        }
        return category.trim().toUpperCase().replace(' ', '_');
    }
}
