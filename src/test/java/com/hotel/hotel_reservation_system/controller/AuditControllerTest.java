package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.model.AuditLog;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.AuditLogRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Map;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuditControllerTest {

    private static final String PROBE_ENTITY = "AuditProbe";

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private AuditLogRepository auditLogRepository;
    @Autowired
    private UserRepository userRepository;

    private Long listedLogId;
    private Long filteredLogId;
    private User actor;

    @BeforeEach
    void seed() {
        actor = new User();
        actor.setFullName("Audit Actor");
        actor.setEmail("audit-actor-" + System.nanoTime() + "@test.local");
        actor.setPasswordHash("hash");
        actor.setRole(UserRole.ADMIN);
        actor.setActive(true);
        actor.setEmailVerified(true);
        actor = userRepository.save(actor);

        AuditLog listed = new AuditLog();
        listed.setActor(actor);
        listed.setAction("AUDIT_TEST_LISTED");
        listed.setEntityType(PROBE_ENTITY);
        listed.setEntityId(1L);
        listed.setDetails("probe listed entry");
        listed.setNewValues(Map.of("status", "OK"));
        listedLogId = auditLogRepository.save(listed).getId();

        AuditLog filtered = new AuditLog();
        filtered.setActor(actor);
        filtered.setAction("AUDIT_TEST_FILTERED");
        filtered.setEntityType(PROBE_ENTITY);
        filtered.setEntityId(2L);
        filtered.setDetails("probe filtered entry");
        filteredLogId = auditLogRepository.save(filtered).getId();
    }

    @AfterEach
    void cleanup() {
        auditLogRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void superAdminCanListAndFilterAuditLogs() throws Exception {
        mockMvc.perform(get("/api/v1/audits")
                        .param("entityType", PROBE_ENTITY)
                        .with(user(principal(UserRole.SUPER_ADMIN))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalItems").value(2));

        mockMvc.perform(get("/api/v1/audits")
                        .param("action", "AUDIT_TEST_FILTERED")
                        .with(user(principal(UserRole.SUPER_ADMIN))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalItems").value(1))
                .andExpect(jsonPath("$.data.items[0].action").value("AUDIT_TEST_FILTERED"))
                .andExpect(jsonPath("$.data.items[0].entityId").value(2));

        mockMvc.perform(get("/api/v1/audits")
                        .param("entityType", PROBE_ENTITY)
                        .param("actorId", String.valueOf(actor.getId()))
                        .with(user(principal(UserRole.SUPER_ADMIN))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalItems").value(2));
    }

    @Test
    void superAdminCanGetAuditLogById() throws Exception {
        mockMvc.perform(get("/api/v1/audits/" + listedLogId)
                        .with(user(principal(UserRole.SUPER_ADMIN))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(listedLogId))
                .andExpect(jsonPath("$.data.action").value("AUDIT_TEST_LISTED"))
                .andExpect(jsonPath("$.data.actorId").value(actor.getId()))
                .andExpect(jsonPath("$.data.actorEmail").value(actor.getEmail()))
                .andExpect(jsonPath("$.data.newValues.status").value("OK"));
    }

    @Test
    void unknownAuditLogReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/v1/audits/999999")
                        .with(user(principal(UserRole.SUPER_ADMIN))))
                .andExpect(status().isNotFound());
    }

    @Test
    void adminCannotReadAuditLogs() throws Exception {
        mockMvc.perform(get("/api/v1/audits")
                        .with(user(principal(UserRole.ADMIN))))
                .andExpect(status().isForbidden());
    }

    @Test
    void frontDeskCannotReadAuditLogs() throws Exception {
        mockMvc.perform(get("/api/v1/audits")
                        .with(user(principal(UserRole.STAFF, StaffDuty.FRONT_DESK))))
                .andExpect(status().isForbidden());
    }

    @Test
    void customerCannotReadAuditLogs() throws Exception {
        mockMvc.perform(get("/api/v1/audits")
                        .with(user(principal(UserRole.CUSTOMER))))
                .andExpect(status().isForbidden());
    }

    @Test
    void anonymousCannotReadAuditLogs() throws Exception {
        mockMvc.perform(get("/api/v1/audits"))
                .andExpect(status().isUnauthorized());
    }

    private CustomUserDetails principal(UserRole role) {
        return principal(role, null);
    }

    private CustomUserDetails principal(UserRole role, StaffDuty duty) {
        User user = new User();
        user.setId(900000L + role.ordinal());
        user.setFullName("Matrix " + role);
        user.setEmail("matrix-" + role.name().toLowerCase() + "@test.local");
        user.setPasswordHash("hash");
        user.setRole(role);
        user.setStaffDuty(duty);
        user.setActive(true);
        user.setEmailVerified(true);
        return new CustomUserDetails(user);
    }
}
