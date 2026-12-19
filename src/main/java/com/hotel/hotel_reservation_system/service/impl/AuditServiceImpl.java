package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.model.AuditLog;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.AuditLogRepository;
import com.hotel.hotel_reservation_system.service.AuditService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;

@Service
@RequiredArgsConstructor
public class AuditServiceImpl implements AuditService {

    private final AuditLogRepository auditLogRepository;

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
}
