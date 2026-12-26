package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.model.SystemSetting;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.AuditLogRepository;
import com.hotel.hotel_reservation_system.repository.SystemSettingRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.security.JwtService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@Testcontainers(disabledWithoutDocker = true)
@SpringBootTest(properties = {
    "spring.flyway.enabled=true",
    "spring.jpa.hibernate.ddl-auto=validate",
    "spring.jpa.database-platform=org.hibernate.dialect.PostgreSQLDialect",
    "spring.datasource.driver-class-name=org.postgresql.Driver"
})
@AutoConfigureMockMvc
class SystemSettingApiIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17")
        .withDatabaseName("hotel_settings_test")
        .withUsername("test")
        .withPassword("test");

    @DynamicPropertySource
    static void datasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired
    private org.springframework.test.web.servlet.MockMvc mockMvc;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private SystemSettingRepository systemSettingRepository;
    @Autowired
    private AuditLogRepository auditLogRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanup() {
        jdbcTemplate.execute("""
                truncate table notifications, reservation_status_history, room_status_history,
                                   stays, refunds, payments, reservations, cleaning_tasks, refresh_tokens,
                                   password_reset_tokens, email_outbox, service_requests,
                                   rooms, room_types, users, audit_logs, system_settings
                restart identity cascade
                """);
    }

    @Test
    void superAdminGetsSettingsWithRedactedConfigStatus() throws Exception {
        User superAdmin = user("ss-super", UserRole.SUPER_ADMIN, null);
        setting("lobby_notice", Map.of("message", "Welcome"), "GENERAL");

        mockMvc.perform(get("/api/v1/system-settings")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(superAdmin))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.settings[0].settingKey").value("lobby_notice"))
                .andExpect(jsonPath("$.data.email.configured").exists())
                .andExpect(jsonPath("$.data.email.provider").value("mailgun"))
                .andExpect(jsonPath("$.data.payment.maxPaymentAmount").exists())
                .andExpect(jsonPath("$.data.payment.simulationMode").exists())
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("apiKey"))));
    }

    @Test
    void superAdminUpdatesExistingSettingWithAuditTrail() throws Exception {
        User superAdmin = user("ss-super", UserRole.SUPER_ADMIN, null);
        SystemSetting setting = setting("lobby_notice", Map.of("message", "Welcome"), "GENERAL");

        mockMvc.perform(put("/api/v1/system-settings/lobby_notice")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(superAdmin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"settingValue\":{\"message\":\"Closed for renovation\"}}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.settingKey").value("lobby_notice"))
                .andExpect(jsonPath("$.data.settingValue.message").value("Closed for renovation"));

        SystemSetting reloaded = systemSettingRepository.findById(setting.getId()).orElseThrow();
        assertThat(reloaded.getSettingValue().get("message")).isEqualTo("Closed for renovation");

        boolean auditExists = auditLogRepository.findAll().stream()
                .anyMatch(log -> "SYSTEM_SETTING_CHANGED".equals(log.getAction())
                        && log.getEntityId() != null
                        && log.getEntityId().equals(setting.getId())
                        && log.getActor() != null
                        && log.getActor().getId().equals(superAdmin.getId()));
        assertThat(auditExists).isTrue();
    }

    @Test
    void updateUnknownSettingReturnsNotFound() throws Exception {
        User superAdmin = user("ss-super", UserRole.SUPER_ADMIN, null);

        mockMvc.perform(put("/api/v1/system-settings/no_such_key")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(superAdmin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"settingValue\":{\"a\":1}}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void sensitiveSettingKeysAreRejected() throws Exception {
        User superAdmin = user("ss-super", UserRole.SUPER_ADMIN, null);
        setting("smtp_password", Map.of("value", "old"), "EMAIL");

        mockMvc.perform(put("/api/v1/system-settings/smtp_password")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(superAdmin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"settingValue\":{\"value\":\"new\"}}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void systemSettingsRestrictedToSuperAdmin() throws Exception {
        User superAdmin = user("ss-super", UserRole.SUPER_ADMIN, null);
        User admin = user("ss-admin", UserRole.ADMIN, null);
        User frontDesk = user("ss-desk", UserRole.STAFF, StaffDuty.FRONT_DESK);

        mockMvc.perform(get("/api/v1/system-settings")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(superAdmin))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/system-settings")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(admin))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/system-settings")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(frontDesk))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/system-settings"))
                .andExpect(status().isUnauthorized());
    }

    private SystemSetting setting(String key, Map<String, Object> value, String category) {
        SystemSetting setting = new SystemSetting();
        setting.setSettingKey(key);
        setting.setSettingValue(value);
        setting.setCategory(category);
        setting.setDescription("test setting");
        setting.setPublic(false);
        return systemSettingRepository.save(setting);
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private String token(User user) {
        CustomUserDetails principal = new CustomUserDetails(user);
        return jwtService.generateAccessToken(principal, Map.of("role", principal.getRole().name()));
    }

    private User user(String prefix, UserRole role, StaffDuty duty) {
        User user = new User();
        user.setFullName(prefix);
        user.setEmail(prefix + "-" + UUID.randomUUID() + "@example.com");
        user.setPhone("+85512345678");
        user.setPasswordHash("encoded");
        user.setRole(role);
        user.setStaffDuty(duty);
        user.setActive(true);
        user.setEmailVerified(true);
        return userRepository.save(user);
    }
}
