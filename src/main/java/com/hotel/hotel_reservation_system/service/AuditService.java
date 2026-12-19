package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.model.User;

import java.util.Map;

public interface AuditService {

    void record(User actor, String action, String entityType, Long entityId,
                Map<String, Object> oldValues, Map<String, Object> newValues, String details);
}
