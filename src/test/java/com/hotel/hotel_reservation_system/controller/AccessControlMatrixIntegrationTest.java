package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.security.JwtService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
class AccessControlMatrixIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17")
        .withDatabaseName("hotel_access_matrix_test")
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
    private JdbcTemplate jdbcTemplate;

    private String adminToken;
    private String superAdminToken;
    private String frontDeskToken;
    private String housekeepingToken;
    private String customerToken;

    @BeforeEach
    void setUpUsers() {
        adminToken = token(user("matrix-admin", UserRole.ADMIN, null));
        superAdminToken = token(user("matrix-super", UserRole.SUPER_ADMIN, null));
        frontDeskToken = token(user("matrix-desk", UserRole.STAFF, StaffDuty.FRONT_DESK));
        housekeepingToken = token(user("matrix-keeper", UserRole.STAFF, StaffDuty.HOUSEKEEPING));
        customerToken = token(user("matrix-customer", UserRole.CUSTOMER, null));
    }

    @AfterEach
    void cleanup() {
        jdbcTemplate.execute("""
                truncate table notifications, reservation_status_history, room_status_history,
                                   stays, payments, reservations, cleaning_tasks, refresh_tokens,
                                   password_reset_tokens, email_outbox, service_requests,
                                   rooms, room_types, users, audit_logs
                restart identity cascade
                """);
    }

    @Test
    void housekeepingListEndpointsAllowOperationalStaffOnly() throws Exception {
        for (String path : new String[]{"/api/v1/housekeeping/tasks", "/api/v1/housekeeping/rooms-to-clean"}) {
            expectAllowedGet(path, adminToken);
            expectAllowedGet(path, superAdminToken);
            expectAllowedGet(path, frontDeskToken);
            expectAllowedGet(path, housekeepingToken);
            expectDeniedGet(path, customerToken);
            expectDeniedGet(path, null);
        }
    }

    @Test
    void housekeepingTaskMutationsFollowDutyRules() throws Exception {
        String createBody = "{\"roomId\":999999}";

        // Create/assign/cancel: FRONT_DESK + admins only
        expectAllowedPost("/api/v1/housekeeping/tasks", adminToken, createBody);
        expectAllowedPost("/api/v1/housekeeping/tasks", superAdminToken, createBody);
        expectAllowedPost("/api/v1/housekeeping/tasks", frontDeskToken, createBody);
        expectDeniedPost("/api/v1/housekeeping/tasks", housekeepingToken, createBody);
        expectDeniedPost("/api/v1/housekeeping/tasks", customerToken, createBody);
        expectDeniedPost("/api/v1/housekeeping/tasks", null, createBody);

        // Start: HOUSEKEEPING + admins only
        expectAllowedPost("/api/v1/housekeeping/tasks/999999/start", adminToken, null);
        expectAllowedPost("/api/v1/housekeeping/tasks/999999/start", superAdminToken, null);
        expectAllowedPost("/api/v1/housekeeping/tasks/999999/start", housekeepingToken, null);
        expectDeniedPost("/api/v1/housekeeping/tasks/999999/start", frontDeskToken, null);
        expectDeniedPost("/api/v1/housekeeping/tasks/999999/start", customerToken, null);

        // Cancel: FRONT_DESK + admins only
        expectAllowedPost("/api/v1/housekeeping/tasks/999999/cancel", adminToken, "{}");
        expectAllowedPost("/api/v1/housekeeping/tasks/999999/cancel", frontDeskToken, "{}");
        expectDeniedPost("/api/v1/housekeeping/tasks/999999/cancel", housekeepingToken, "{}");
        expectDeniedPost("/api/v1/housekeeping/tasks/999999/cancel", customerToken, "{}");

        // Task detail: operational staff only
        expectAuthorizedMissingGet("/api/v1/housekeeping/tasks/999999", adminToken);
        expectAuthorizedMissingGet("/api/v1/housekeeping/tasks/999999", housekeepingToken);
        expectDeniedGet("/api/v1/housekeeping/tasks/999999", customerToken);
        expectDeniedGet("/api/v1/housekeeping/tasks/999999", null);
    }

    @Test
    void staffManagementEndpointsRestrictedToAdmins() throws Exception {
        expectAllowedGet("/api/v1/users/staff", adminToken);
        expectAllowedGet("/api/v1/users/staff", superAdminToken);
        expectDeniedGet("/api/v1/users/staff", frontDeskToken);
        expectDeniedGet("/api/v1/users/staff", housekeepingToken);
        expectDeniedGet("/api/v1/users/staff", customerToken);
        expectDeniedGet("/api/v1/users/staff", null);

        expectAuthorizedMissingGet("/api/v1/users/staff/999999", adminToken);
        expectDeniedGet("/api/v1/users/staff/999999", frontDeskToken);
        expectDeniedGet("/api/v1/users/staff/999999", customerToken);

        expectAllowedPatch("/api/v1/users/staff/999999", adminToken, "{}");
        expectDeniedPatch("/api/v1/users/staff/999999", housekeepingToken, "{}");
        expectDeniedPatch("/api/v1/users/staff/999999", customerToken, "{}");

        expectAllowedPatch("/api/v1/users/staff/999999/active", adminToken, "{\"active\":true}");
        expectDeniedPatch("/api/v1/users/staff/999999/active", frontDeskToken, "{\"active\":true}");
        expectDeniedPatch("/api/v1/users/staff/999999/active", customerToken, "{\"active\":true}");

        expectAllowedPost("/api/v1/users/staff/999999/password-reset", adminToken, null);
        expectAllowedPost("/api/v1/users/staff/999999/password-reset", superAdminToken, null);
        expectDeniedPost("/api/v1/users/staff/999999/password-reset", frontDeskToken, null);
        expectDeniedPost("/api/v1/users/staff/999999/password-reset", customerToken, null);
        expectDeniedPost("/api/v1/users/staff/999999/password-reset", null, null);
    }

    @Test
    void auditLogEndpointsRestrictedToSuperAdmin() throws Exception {
        expectAllowedGet("/api/v1/audits", superAdminToken);
        expectAuthorizedMissingGet("/api/v1/audits/999999", superAdminToken);
        expectDeniedGet("/api/v1/audits", adminToken);
        expectDeniedGet("/api/v1/audits", frontDeskToken);
        expectDeniedGet("/api/v1/audits", housekeepingToken);
        expectDeniedGet("/api/v1/audits", customerToken);
        expectDeniedGet("/api/v1/audits", null);
        expectDeniedGet("/api/v1/audits/999999", adminToken);
    }

    @Test
    void hotelAdminEndpointsRestrictedToSuperAdmin() throws Exception {
        expectAllowedGet("/api/v1/users/hotel-admins", superAdminToken);
        expectAuthorizedMissingGet("/api/v1/users/hotel-admins/999999", superAdminToken);
        expectDeniedGet("/api/v1/users/hotel-admins", adminToken);
        expectDeniedGet("/api/v1/users/hotel-admins", frontDeskToken);
        expectDeniedGet("/api/v1/users/hotel-admins", housekeepingToken);
        expectDeniedGet("/api/v1/users/hotel-admins", customerToken);
        expectDeniedGet("/api/v1/users/hotel-admins", null);
        expectDeniedGet("/api/v1/users/hotel-admins/999999", adminToken);
        expectDeniedGet("/api/v1/users/hotel-admins/999999", frontDeskToken);

        String body = "{\"fullName\":\"Matrix Admin\",\"email\":\"matrix-admin@example.com\","
                + "\"phone\":\"012345678\",\"password\":\"Str0ng!Pass\"}";
        expectDeniedPost("/api/v1/users/hotel-admins", adminToken, body);
        expectDeniedPost("/api/v1/users/hotel-admins", frontDeskToken, body);
        expectDeniedPost("/api/v1/users/hotel-admins", customerToken, body);
        expectDeniedPost("/api/v1/users/hotel-admins", null, body);

        mockMvc.perform(post("/api/v1/users/hotel-admins")
                        .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isCreated());

        expectAllowedPatch("/api/v1/users/hotel-admins/999999/active", superAdminToken, "{\"active\":false}");
        expectDeniedPatch("/api/v1/users/hotel-admins/999999/active", adminToken, "{\"active\":false}");
        expectDeniedPatch("/api/v1/users/hotel-admins/999999/active", frontDeskToken, "{\"active\":false}");
        expectDeniedPatch("/api/v1/users/hotel-admins/999999/active", null, "{\"active\":false}");
    }

    @Test
    void systemSettingsEndpointsRestrictedToSuperAdmin() throws Exception {
        expectAllowedGet("/api/v1/system-settings", superAdminToken);
        expectDeniedGet("/api/v1/system-settings", adminToken);
        expectDeniedGet("/api/v1/system-settings", frontDeskToken);
        expectDeniedGet("/api/v1/system-settings", housekeepingToken);
        expectDeniedGet("/api/v1/system-settings", customerToken);
        expectDeniedGet("/api/v1/system-settings", null);

        String body = "{\"settingValue\":{\"a\":1}}";
        mockMvc.perform(put("/api/v1/system-settings/no_such_key")
                        .header(HttpHeaders.AUTHORIZATION, bearer(superAdminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/system-settings/no_such_key")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/system-settings/no_such_key")
                        .header(HttpHeaders.AUTHORIZATION, bearer(frontDeskToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/v1/system-settings/no_such_key")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void dashboardEndpointsRestrictedToAdmins() throws Exception {
        for (String path : new String[]{
                "/api/v1/dashboard/summary",
                "/api/v1/dashboard/rooms",
                "/api/v1/dashboard/staff",
                "/api/v1/dashboard/reservations"}) {
            expectAllowedGet(path, adminToken);
            expectAllowedGet(path, superAdminToken);
            expectDeniedGet(path, frontDeskToken);
            expectDeniedGet(path, housekeepingToken);
            expectDeniedGet(path, customerToken);
            expectDeniedGet(path, null);
        }
    }

    @Test
    void serviceRequestAdminEndpointsAllowOperationalStaffOnly() throws Exception {
        expectAllowedGet("/api/v1/staff/service-requests", adminToken);
        expectAllowedGet("/api/v1/staff/service-requests", superAdminToken);
        expectAllowedGet("/api/v1/staff/service-requests", frontDeskToken);
        expectAllowedGet("/api/v1/staff/service-requests", housekeepingToken);
        expectDeniedGet("/api/v1/staff/service-requests", customerToken);
        expectDeniedGet("/api/v1/staff/service-requests", null);

        expectAuthorizedMissingGet("/api/v1/staff/service-requests/999999", adminToken);
        expectAuthorizedMissingGet("/api/v1/staff/service-requests/999999", frontDeskToken);
        expectDeniedGet("/api/v1/staff/service-requests/999999", customerToken);
    }

    @Test
    void openApiDocumentationIncludesIssueEndpoints() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paths['/api/v1/housekeeping/tasks']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/housekeeping/rooms-to-clean']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/staff']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/staff/{userId}/active']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/staff/{userId}/password-reset']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/dashboard/summary']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/dashboard/reservations']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/staff/service-requests']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/audits']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/audits/{auditId}']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/reports/revenue']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/reports/payments']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/reports/refunds']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/reports/reservations']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/reports/inventory']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/reports/occupancy']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/reports/staff']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/hotel-admins']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/hotel-admins/{userId}']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/users/hotel-admins/{userId}/active']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/system-settings']").exists())
                .andExpect(jsonPath("$.paths['/api/v1/system-settings/{settingKey}']").exists());
    }

    private void expectAllowedGet(String path, String token) throws Exception {
        mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isOk());
    }

    private void expectAuthorizedMissingGet(String path, String token) throws Exception {
        mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, bearer(token)))
                .andExpect(status().isNotFound());
    }

    private void expectDeniedGet(String path, String token) throws Exception {
        var request = get(path);
        if (token != null) {
            request = request.header(HttpHeaders.AUTHORIZATION, bearer(token));
        }
        mockMvc.perform(request).andExpect(status().is4xxClientError());
    }

    private void expectAllowedPost(String path, String token, String body) throws Exception {
        var request = post(path).header(HttpHeaders.AUTHORIZATION, bearer(token))
                .contentType(MediaType.APPLICATION_JSON);
        if (body != null) {
            request = request.content(body);
        }
        mockMvc.perform(request).andExpect(status().is4xxClientError());
    }

    private void expectDeniedPost(String path, String token, String body) throws Exception {
        var request = post(path).contentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            request = request.header(HttpHeaders.AUTHORIZATION, bearer(token));
        }
        if (body != null) {
            request = request.content(body);
        }
        if (token == null) {
            mockMvc.perform(request).andExpect(status().isUnauthorized());
        } else {
            mockMvc.perform(request).andExpect(status().isForbidden());
        }
    }

    private void expectAllowedPatch(String path, String token, String body) throws Exception {
        mockMvc.perform(patch(path)
                        .header(HttpHeaders.AUTHORIZATION, bearer(token))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().is4xxClientError());
    }

    private void expectDeniedPatch(String path, String token, String body) throws Exception {
        var request = patch(path)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body);
        if (token != null) {
            request = request.header(HttpHeaders.AUTHORIZATION, bearer(token));
        }
        if (token == null) {
            mockMvc.perform(request).andExpect(status().isUnauthorized());
        } else {
            mockMvc.perform(request).andExpect(status().isForbidden());
        }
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
