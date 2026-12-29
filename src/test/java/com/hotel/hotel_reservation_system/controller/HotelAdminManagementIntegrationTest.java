package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.model.AuditLog;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.AuditLogRepository;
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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
class HotelAdminManagementIntegrationTest {

    @Container
    static final PostgreSQLContainer postgres = new PostgreSQLContainer("postgres:17")
        .withDatabaseName("hotel_admins_test")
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
    private AuditLogRepository auditLogRepository;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void cleanup() {
        jdbcTemplate.execute("""
                truncate table notifications, reservation_status_history, room_status_history,
                                   stays, refunds, payments, reservations, cleaning_tasks, refresh_tokens,
                                   password_reset_tokens, email_outbox, service_requests,
                                   rooms, room_types, users, audit_logs
                restart identity cascade
                """);
    }

    @Test
    void superAdminCreatesHotelAdminWithAdminRoleAndAuditTrail() throws Exception {
        User superAdmin = user("ha-super", UserRole.SUPER_ADMIN, null);

        mockMvc.perform(post("/api/v1/users/hotel-admins")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(superAdmin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Hotel Admin One","email":"ha-one@example.com",
                                 "phone":"012345678","password":"Str0ng!Pass"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.role").value("ADMIN"))
                .andExpect(jsonPath("$.data.active").value(true))
                .andExpect(jsonPath("$.data.staffDuty").doesNotExist());

        User created = userRepository.findByEmailIgnoreCase("ha-one@example.com").orElseThrow();
        assertThat(created.getRole()).isEqualTo(UserRole.ADMIN);
        assertThat(created.getStaffDuty()).isNull();

        boolean auditExists = auditLogRepository.findAll().stream()
                .anyMatch(log -> "HOTEL_ADMIN_CREATED".equals(log.getAction())
                        && log.getEntityId() != null
                        && log.getEntityId().equals(created.getId())
                        && log.getActor() != null
                        && log.getActor().getId().equals(superAdmin.getId()));
        assertThat(auditExists).isTrue();
    }

    @Test
    void superAdminListsUpdatesAndTogglesHotelAdmin() throws Exception {
        User superAdmin = user("ha-super", UserRole.SUPER_ADMIN, null);
        User admin = user("ha-target", UserRole.ADMIN, null);

        mockMvc.perform(get("/api/v1/users/hotel-admins")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(superAdmin))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalItems").value(1))
                .andExpect(jsonPath("$.data.items[0].email").value(admin.getEmail()));

        mockMvc.perform(get("/api/v1/users/hotel-admins/" + admin.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(superAdmin))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.role").value("ADMIN"))
                .andExpect(jsonPath("$.data.active").value(true));

        mockMvc.perform(patch("/api/v1/users/hotel-admins/" + admin.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(superAdmin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Renamed Admin\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Renamed Admin"));

        mockMvc.perform(patch("/api/v1/users/hotel-admins/" + admin.getId() + "/active")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(superAdmin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.active").value(false));

        assertThat(userRepository.findById(admin.getId()).orElseThrow().isActive()).isFalse();
        assertThat(auditLogRepository.findAll().stream()
                .map(AuditLog::getAction)
                .toList())
                .contains("HOTEL_ADMIN_UPDATED", "HOTEL_ADMIN_DEACTIVATED");
    }

    @Test
    void nonAdminAccountCannotBeManagedAsHotelAdmin() throws Exception {
        User superAdmin = user("ha-super", UserRole.SUPER_ADMIN, null);
        User staff = user("ha-staff", UserRole.STAFF, StaffDuty.FRONT_DESK);

        mockMvc.perform(get("/api/v1/users/hotel-admins/" + staff.getId())
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(superAdmin))))
                .andExpect(status().isNotFound());

        mockMvc.perform(patch("/api/v1/users/hotel-admins/" + staff.getId() + "/active")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(superAdmin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isNotFound());
    }

    @Test
    void hotelAdminEndpointsRestrictedToSuperAdmin() throws Exception {
        User superAdmin = user("ha-super", UserRole.SUPER_ADMIN, null);
        User admin = user("ha-admin", UserRole.ADMIN, null);
        User frontDesk = user("ha-desk", UserRole.STAFF, StaffDuty.FRONT_DESK);
        User customer = user("ha-customer", UserRole.CUSTOMER, null);
        String body = "{\"fullName\":\"X Admin\",\"email\":\"x-admin@example.com\","
                + "\"phone\":\"012345678\",\"password\":\"Str0ng!Pass\"}";

        mockMvc.perform(get("/api/v1/users/hotel-admins")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(superAdmin))))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/v1/users/hotel-admins")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(admin))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/users/hotel-admins")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(admin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/users/hotel-admins")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(frontDesk))))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/v1/users/hotel-admins")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(customer))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/v1/users/hotel-admins")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isUnauthorized());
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
