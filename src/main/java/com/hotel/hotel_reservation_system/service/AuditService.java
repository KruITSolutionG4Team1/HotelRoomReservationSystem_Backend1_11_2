package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.response.audit.AuditLogResponse;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.model.User;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.Map;

public interface AuditService {

    void record(User actor, String action, String entityType, Long entityId,
                Map<String, Object> oldValues, Map<String, Object> newValues, String details);

    void recordCurrent(String action, String entityType, Long entityId,
                       Map<String, Object> oldValues, Map<String, Object> newValues, String details);

    PageResponse<AuditLogResponse> search(Long actorId, String action, String entityType, Long entityId,
                                          LocalDateTime from, LocalDateTime to, Pageable pageable);

    AuditLogResponse getById(Long auditId);
}
