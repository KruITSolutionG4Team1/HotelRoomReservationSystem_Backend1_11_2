package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.service.AuthService;
import com.hotel.hotel_reservation_system.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;
    @MockitoBean
    private UserService userService;

    @Test
    void meRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void staffEndpointRejectsAnonymous() throws Exception {
        mockMvc.perform(post("/api/v1/users/staff")
                        .contentType("application/json")
                        .content(validStaffBody()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void staffEndpointRejectsCustomer() throws Exception {
        mockMvc.perform(post("/api/v1/users/staff")
                        .with(user(principal(UserRole.CUSTOMER)))
                        .contentType("application/json")
                        .content(validStaffBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void staffEndpointAllowsAdmin() throws Exception {
        mockMvc.perform(post("/api/v1/users/staff")
                        .with(user(principal(UserRole.ADMIN)))
                        .contentType("application/json")
                        .content(validStaffBody()))
                .andExpect(status().isOk());
    }

    @Test
    void businessEndpointRejectsAnonymous() throws Exception {
        mockMvc.perform(get("/api/v1/reservations"))
                .andExpect(status().isUnauthorized());
    }

    private CustomUserDetails principal(UserRole role) {
        User u = new User();
        u.setId(1L); u.setEmail("u@example.com"); u.setPasswordHash("pw");
        u.setRole(role); u.setActive(true); u.setEmailVerified(true);
        return new CustomUserDetails(u);
    }

    private String validStaffBody() {
        return """
                {"fullName":"Front Desk","email":"frontdesk@example.com","phone":"+85512345679","password":"Password1!","role":"STAFF","staffDuty":"FRONT_DESK"}
                """;
    }
}
