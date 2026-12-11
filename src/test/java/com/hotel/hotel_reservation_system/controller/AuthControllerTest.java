package com.hotel.hotel_reservation_system.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hotel.hotel_reservation_system.dto.request.auth.LoginRequest;
import com.hotel.hotel_reservation_system.dto.request.auth.RegisterRequest;
import com.hotel.hotel_reservation_system.dto.response.auth.AuthUserResponse;
import com.hotel.hotel_reservation_system.dto.response.auth.LoginResponse;
import com.hotel.hotel_reservation_system.dto.response.auth.RegisterResponse;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.security.AuthRateLimiter;
import com.hotel.hotel_reservation_system.service.AuthService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthService authService;
    @Mock
    private AuthRateLimiter authRateLimiter;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(authService, authRateLimiter)).build();
    }

    @Test
    void registerReturnsContract() throws Exception {
        doNothing().when(authRateLimiter).check(any(), any());
        RegisterRequest request = new RegisterRequest();
        request.setFullName("Test User");
        request.setEmail("test@example.com");
        request.setPhone("+85512345678");
        request.setPassword("Password1!");

        when(authService.register(any())).thenReturn(RegisterResponse.builder()
                .id(1L).fullName("Test User").email("test@example.com")
                .role(UserRole.CUSTOMER).emailVerified(false)
                .message("Registration successful. Please verify your email.").build());

        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.email").value("test@example.com"))
                .andExpect(jsonPath("$.data.role").value("CUSTOMER"));
    }

    @Test
    void loginReturnsTokenContract() throws Exception {
        doNothing().when(authRateLimiter).check(any(), any());
        LoginRequest request = new LoginRequest();
        request.setEmail("test@example.com");
        request.setPassword("Password1!");

        when(authService.login(any())).thenReturn(LoginResponse.builder()
                .accessToken("access")
                .refreshToken("refresh")
                .tokenType("Bearer")
                .expiresIn(900)
                .expiresInMs(900000)
                .user(AuthUserResponse.builder().id(1L).email("test@example.com").role(UserRole.CUSTOMER).emailVerified(true).build())
                .build());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").value("access"))
                .andExpect(jsonPath("$.data.refreshToken").value("refresh"))
                .andExpect(jsonPath("$.data.tokenType").value("Bearer"))
                .andExpect(jsonPath("$.data.expiresIn").value(900))
                .andExpect(jsonPath("$.data.expiresInMs").value(900000))
                .andExpect(jsonPath("$.data.user.role").value("CUSTOMER"));
    }

    @Test
    void meReturnsCurrentUser() throws Exception {
        when(authService.getCurrentUser()).thenReturn(AuthUserResponse.builder()
                .id(1L).email("test@example.com").role(UserRole.CUSTOMER).emailVerified(true).build());

        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.email").value("test@example.com"));
    }
}
