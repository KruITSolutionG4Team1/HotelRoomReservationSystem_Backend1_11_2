package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.response.audit.AuditLogResponse;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.model.AuditLog;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.AuditLogRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CurrentUserProvider;
import com.hotel.hotel_reservation_system.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuditServiceImpl implements AuditService {

    private final AuditLogRepository auditLogRepository;
    private final CurrentUserProvider currentUserProvider;
    private final UserRepository userRepository;

    @Override
    @Transactional
    public void record(User actor, String action, String entityType, Long entityId,
                       Map<String, Object> oldValues, Map<String, Object> newValues, String details) {
        AuditLog log = new AuditLog();
        log.setActor(actor);
        log.setAction(action);
        log.setEntityType(entityType);
        log.setEntityId(entityId);
        log.setOldValues(oldValues);
        log.setNewValues(newValues);
        log.setDetails(details);
        auditLogRepository.save(log);
    }

    @Override
    @Transactional
    public void recordCurrent(String action, String entityType, Long entityId,
                              Map<String, Object> oldValues, Map<String, Object> newValues, String details) {
        record(resolveCurrentActor(), action, entityType, entityId, oldValues, newValues, details);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AuditLogResponse> search(Long actorId, String action, String entityType, Long entityId,
                                                 LocalDateTime from, LocalDateTime to, Pageable pageable) {
        Specification<AuditLog> spec = (root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            if (actorId != null) {
                predicates.add(cb.equal(root.get("actor").get("id"), actorId));
            }
            if (action != null && !action.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("action")), action.trim().toLowerCase()));
            }
            if (entityType != null && !entityType.isBlank()) {
                predicates.add(cb.equal(cb.lower(root.get("entityType")), entityType.trim().toLowerCase()));
            }
            if (entityId != null) {
                predicates.add(cb.equal(root.get("entityId"), entityId));
            }
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThan(root.get("createdAt"), to));
            }
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
        Pageable sorted = pageable.getSort().isSorted()
                ? pageable
                : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                        Sort.by(Sort.Direction.DESC, "createdAt"));
        Page<AuditLog> page = auditLogRepository.findAll(spec, sorted);
        return PageResponse.from(page, AuditLogResponse::from);
    }

    @Override
    @Transactional(readOnly = true)
    public AuditLogResponse getById(Long auditId) {
        AuditLog log = auditLogRepository.findById(auditId)
                .orElseThrow(() -> new ResourceNotFoundException("Audit log not found"));
        return AuditLogResponse.from(log);
    }

    private User resolveCurrentActor() {
        return currentUserProvider.principal()
                .flatMap(principal -> userRepository.findById(principal.getId()))
                .orElse(null);
    }
}
