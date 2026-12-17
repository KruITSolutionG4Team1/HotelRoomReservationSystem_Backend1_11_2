package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.request.service_request.AssignServiceRequest;
import com.hotel.hotel_reservation_system.dto.request.service_request.CancelServiceRequest;
import com.hotel.hotel_reservation_system.dto.request.service_request.CompleteServiceRequest;
import com.hotel.hotel_reservation_system.dto.request.service_request.CreateServiceRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.service_request.ServiceRequestResponse;
import com.hotel.hotel_reservation_system.enums.NotificationType;
import com.hotel.hotel_reservation_system.enums.ServiceRequestStatus;
import com.hotel.hotel_reservation_system.enums.UserRole;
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

import java.time.LocalDateTime;
import java.time.ZoneOffset;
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

    @Override
    public PageResponse<ServiceRequestResponse> getRequests(ServiceRequestStatus status, String category,
                                                            Long assignedToUserId, Long reservationId, Pageable pageable) {
        String normalizedCategory = category == null || category.isBlank() ? null : normalizeCategory(category);
        if (normalizedCategory != null && !ALLOWED_CATEGORIES.contains(normalizedCategory)) {
            throw new BadRequestException("Unsupported service request category");
        }
        Page<ServiceRequest> page = serviceRequestRepository.searchForStaff(status, normalizedCategory, assignedToUserId, reservationId, pageable);
        return PageResponse.from(page, serviceRequestMapper::toResponse);
    }

    @Override
    public ServiceRequestResponse getRequest(Long requestId) {
        return serviceRequestMapper.toResponse(getRequestForStaff(requestId));
    }

    @Override
    @Transactional
    public ServiceRequestResponse assign(Long requestId, AssignServiceRequest request) {
        ServiceRequest entity = getRequestForStaff(requestId);
        ensureNotTerminal(entity);
        User assignee = userRepository.findById(request.getAssignedToUserId())
                .orElseThrow(() -> new ResourceNotFoundException("Assigned user not found"));
        if (!assignee.isActive() || assignee.getRole() == UserRole.CUSTOMER) {
            throw new BadRequestException("Assigned user must be an active staff/admin user");
        }
        entity.setAssignedTo(assignee);
        if (entity.getStatus() == ServiceRequestStatus.REQUESTED) {
            entity.setStatus(ServiceRequestStatus.ACKNOWLEDGED);
        }
        ServiceRequest saved = serviceRequestRepository.save(entity);
        notifyCustomer(saved, "Service request assigned",
                "Your service request '" + saved.getTitle() + "' was assigned to staff.");
        return serviceRequestMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public ServiceRequestResponse acknowledge(Long requestId) {
        ServiceRequest entity = getRequestForStaff(requestId);
        transition(entity, ServiceRequestStatus.ACKNOWLEDGED);
        entity.setResolvedAt(null);
        ServiceRequest saved = serviceRequestRepository.save(entity);
        notifyCustomer(saved, "Service request acknowledged",
                "Your service request '" + saved.getTitle() + "' was acknowledged.");
        return serviceRequestMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public ServiceRequestResponse start(Long requestId) {
        ServiceRequest entity = getRequestForStaff(requestId);
        transition(entity, ServiceRequestStatus.IN_PROGRESS);
        entity.setResolvedAt(null);
        ServiceRequest saved = serviceRequestRepository.save(entity);
        notifyCustomer(saved, "Service request in progress",
                "Your service request '" + saved.getTitle() + "' is now in progress.");
        return serviceRequestMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public ServiceRequestResponse complete(Long requestId, CompleteServiceRequest request) {
        ServiceRequest entity = getRequestForStaff(requestId);
        transition(entity, ServiceRequestStatus.COMPLETED);
        entity.setResolutionNotes(request.getResolutionNotes().trim());
        entity.setResolvedAt(LocalDateTime.now(ZoneOffset.UTC));
        ServiceRequest saved = serviceRequestRepository.save(entity);
        notifyCustomer(saved, "Service request completed",
                "Your service request '" + saved.getTitle() + "' was completed.");
        return serviceRequestMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public ServiceRequestResponse cancel(Long requestId, CancelServiceRequest request) {
        ServiceRequest entity = getRequestForStaff(requestId);
        transition(entity, ServiceRequestStatus.CANCELED);
        if (request != null && request.getResolutionNotes() != null && !request.getResolutionNotes().isBlank()) {
            entity.setResolutionNotes(request.getResolutionNotes().trim());
        }
        entity.setResolvedAt(LocalDateTime.now(ZoneOffset.UTC));
        ServiceRequest saved = serviceRequestRepository.save(entity);
        notifyCustomer(saved, "Service request canceled",
                "Your service request '" + saved.getTitle() + "' was canceled.");
        return serviceRequestMapper.toResponse(saved);
    }

    private ServiceRequest getRequestForStaff(Long requestId) {
        return serviceRequestRepository.findWithDetailsById(requestId)
                .orElseThrow(() -> new ResourceNotFoundException("Service request not found"));
    }

    private void ensureNotTerminal(ServiceRequest request) {
        if (request.getStatus() == ServiceRequestStatus.COMPLETED || request.getStatus() == ServiceRequestStatus.CANCELED) {
            throw new BadRequestException("Service request is already " + request.getStatus().name().toLowerCase());
        }
    }

    private void transition(ServiceRequest request, ServiceRequestStatus target) {
        ServiceRequestStatus current = request.getStatus();
        if (current == target) {
            throw new BadRequestException("Service request is already " + target.name().toLowerCase());
        }
        boolean allowed = switch (current) {
            case REQUESTED -> target == ServiceRequestStatus.ACKNOWLEDGED
                    || target == ServiceRequestStatus.IN_PROGRESS
                    || target == ServiceRequestStatus.CANCELED;
            case ACKNOWLEDGED -> target == ServiceRequestStatus.IN_PROGRESS
                    || target == ServiceRequestStatus.CANCELED;
            case IN_PROGRESS -> target == ServiceRequestStatus.COMPLETED
                    || target == ServiceRequestStatus.CANCELED;
            case COMPLETED, CANCELED -> false;
        };
        if (!allowed) {
            throw new BadRequestException("Cannot transition service request from " + current + " to " + target);
        }
        request.setStatus(target);
    }

    private void notifyCustomer(ServiceRequest request, String title, String message) {
        notificationService.notifyUser(
                request.getCustomer().getId(),
                NotificationType.SERVICE,
                title,
                message,
                "SERVICE_REQUEST",
                request.getId()
        );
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
