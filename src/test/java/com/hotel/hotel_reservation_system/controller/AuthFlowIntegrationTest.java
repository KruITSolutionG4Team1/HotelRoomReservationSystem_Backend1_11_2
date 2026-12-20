package com.hotel.hotel_reservation_system.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.service.EmailService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties =
        "spring.datasource.url=jdbc:h2:mem:auth_flow;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
class AuthFlowIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private EmailService emailService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void registerVerifyLoginRefreshLogoutAndResetLifecycle() throws Exception {
        String email = "flow.customer@example.com";

        MvcResult register = postJson("/api/v1/auth/register", registerBody(email, "+85512345678", "Password1!"));
        assertEquals(200, register.getResponse().getStatus());
        assertFalse(read(register).path("data").path("emailVerified").asBoolean());

        assertEquals(401, postJson("/api/v1/auth/login", loginBody(email, "Password1!")).getResponse().getStatus());

        String verifyToken = lastVerificationToken(email);
        assertEquals(200, postJson("/api/v1/auth/verify-email", "{\"token\":\"" + verifyToken + "\"}").getResponse().getStatus());

        JsonNode session = login(email, "Password1!", 200);
        String access = session.path("accessToken").asText();
        String refresh = session.path("refreshToken").asText();

        mockMvc.perform(get("/api/v1/auth/me").header("Authorization", "Bearer " + access))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value(email));

        JsonNode rotated = loginEntity("/api/v1/auth/refresh", "{\"refreshToken\":\"" + refresh + "\"}", 200);
        String refresh2 = rotated.path("refreshToken").asText();
        assertFalse(refresh2.isBlank());

        assertEquals(200, postJson("/api/v1/auth/logout", "{\"refreshToken\":\"" + refresh2 + "\"}").getResponse().getStatus());
        assertEquals(401, postJson("/api/v1/auth/refresh", "{\"refreshToken\":\"" + refresh2 + "\"}").getResponse().getStatus());

        assertEquals(200, postJson("/api/v1/auth/forgot-password", "{\"email\":\"" + email + "\"}").getResponse().getStatus());
        String resetToken = lastResetToken(email);
        assertEquals(200, postJson("/api/v1/auth/reset-password",
                "{\"token\":\"" + resetToken + "\",\"newPassword\":\"NewPassword1!\"}").getResponse().getStatus());

        assertEquals(401, postJson("/api/v1/auth/login", loginBody(email, "Password1!")).getResponse().getStatus());
        login(email, "NewPassword1!", 200);
    }

    @Test
    void resendVerificationBeforeEmailIsConfirmedThenLoginBlocked() throws Exception {
        String email = "flow.resend@example.com";
        assertEquals(200, postJson("/api/v1/auth/register", registerBody(email, "+85512345680", "Password1!")).getResponse().getStatus());
        assertEquals(200, postJson("/api/v1/auth/resend-verification", "{\"email\":\"" + email + "\"}").getResponse().getStatus());
        assertEquals(401, postJson("/api/v1/auth/login", loginBody(email, "Password1!")).getResponse().getStatus());
    }

    @Test
    void loginIsRateLimitedAfterRepeatedFailures() throws Exception {
        String email = "flow.bruteforce@example.com";
        for (int i = 0; i < 10; i++) {
            assertEquals(401, postJson("/api/v1/auth/login", loginBody(email, "WrongPass1!")).getResponse().getStatus());
        }
        assertEquals(429, postJson("/api/v1/auth/login", loginBody(email, "WrongPass1!")).getResponse().getStatus());
    }

    @Test
    void adminCanCreateStaffButCustomerRoleIsRejected() throws Exception {
        String adminEmail = "flow.admin@example.com";
        seedAdmin(adminEmail, "AdminPass1!");
        String adminToken = login(adminEmail, "AdminPass1!", 200).path("accessToken").asText();

        String staffBody = """
                {"fullName":"Front Desk","email":"flow.staff@example.com","phone":"+85512345681","password":"Password1!","role":"STAFF","staffDuty":"FRONT_DESK"}
                """;
        MvcResult created = postJsonAuth("/api/v1/users/staff", staffBody, adminToken);
        assertEquals(200, created.getResponse().getStatus());
        assertEquals("STAFF", read(created).path("data").path("role").asText());

        String customerBody = """
                {"fullName":"Nope","email":"flow.nope@example.com","phone":"+85512345682","password":"Password1!","role":"CUSTOMER"}
                """;
        assertEquals(400, postJsonAuth("/api/v1/users/staff", customerBody, adminToken).getResponse().getStatus());

        assertEquals(401, postJson("/api/v1/users/staff", staffBody).getResponse().getStatus());
    }

    @Test
    void stubBusinessEndpointsRequireAuthentication() throws Exception {
        assertEquals(401, mockMvc.perform(get("/api/v1/rooms")).andReturn().getResponse().getStatus());
        assertEquals(401, mockMvc.perform(get("/api/v1/reservations")).andReturn().getResponse().getStatus());
    }

    private void seedAdmin(String email, String rawPassword) {
        User admin = new User();
        admin.setFullName("Flow Admin");
        admin.setEmail(email);
        admin.setPasswordHash(passwordEncoder.encode(rawPassword));
        admin.setRole(UserRole.ADMIN);
        admin.setActive(true);
        admin.setEmailVerified(true);
        userRepository.save(admin);
    }

    private JsonNode login(String email, String password, int expectedStatus) throws Exception {
        return loginEntity("/api/v1/auth/login", loginBody(email, password), expectedStatus);
    }

    private JsonNode loginEntity(String url, String body, int expectedStatus) throws Exception {
        MvcResult result = postJson(url, body);
        assertEquals(expectedStatus, result.getResponse().getStatus());
        return read(result).path("data");
    }

    private MvcResult postJson(String url, String body) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
    }

    private MvcResult postJsonAuth(String url, String body, String token) throws Exception {
        return mockMvc.perform(post(url).header("Authorization", "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
    }

    private JsonNode read(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }

    private String lastVerificationToken(String email) {
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(emailService, atLeastOnce()).sendVerificationEmail(eq(email), anyString(), captor.capture());
        return tokenFrom(captor.getValue());
    }

    private String lastResetToken(String email) {
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(emailService, atLeastOnce()).sendPasswordResetEmail(eq(email), anyString(), captor.capture());
        return tokenFrom(captor.getValue());
    }

    private String tokenFrom(String link) {
        int idx = link.indexOf("token=");
        assertTrue(idx >= 0, "email link must contain a token");
        return link.substring(idx + "token=".length());
    }

    private String registerBody(String email, String phone, String password) {
        return "{\"fullName\":\"Flow User\",\"email\":\"" + email + "\",\"phone\":\"" + phone
                + "\",\"password\":\"" + password + "\"}";
    }

    private String loginBody(String email, String password) {
        return "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}";
    }
}
