package com.hotel.hotel_reservation_system.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hotel.hotel_reservation_system.service.EmailService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties =
        "spring.datasource.url=jdbc:h2:mem:otp_flow;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
class OtpVerificationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private EmailService emailService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void requestOtpThenVerifyOtpThenLoginLifecycle() throws Exception {
        String email = "otp.customer@example.com";

        // Registration blocks login until the email is verified.
        assertEquals(200, postJson("/api/v1/auth/register",
                "{\"fullName\":\"Otp User\",\"email\":\"" + email + "\",\"phone\":\"+85512345690\",\"password\":\"Password1!\"}")
                .getResponse().getStatus());
        assertEquals(401, postJson("/api/v1/auth/login",
                "{\"email\":\"" + email + "\",\"password\":\"Password1!\"}").getResponse().getStatus());

        // Request an OTP (anonymous access, generic anti-enumeration response).
        MvcResult requestOtp = postJson("/api/v1/auth/request-otp", "{\"email\":\"" + email + "\"}");
        assertEquals(200, requestOtp.getResponse().getStatus());
        String message = objectMapper.readTree(requestOtp.getResponse().getContentAsString()).path("message").asText();
        assertTrue(message.toLowerCase().contains("if the account exists"),
                "request-otp must not reveal whether the account exists: " + message);

        String code = lastOtpCode(email);
        assertTrue(code.matches("\\d{6}"));

        // Wrong code is rejected without verifying the account.
        assertEquals(400, postJson("/api/v1/auth/verify-otp",
                "{\"email\":\"" + email + "\",\"code\":\"000000\"}").getResponse().getStatus());

        // Correct code verifies the email and sends the welcome email.
        assertEquals(200, postJson("/api/v1/auth/verify-otp",
                "{\"email\":\"" + email + "\",\"code\":\"" + code + "\"}").getResponse().getStatus());
        verify(emailService, atLeastOnce()).sendWelcomeEmail(eq(email), anyString());

        // Login now succeeds; the same OTP cannot be reused.
        assertEquals(200, postJson("/api/v1/auth/login",
                "{\"email\":\"" + email + "\",\"password\":\"Password1!\"}").getResponse().getStatus());
        assertEquals(400, postJson("/api/v1/auth/verify-otp",
                "{\"email\":\"" + email + "\",\"code\":\"" + code + "\"}").getResponse().getStatus());
    }

    @Test
    void requestOtpForUnknownAccountIsGenericAndSilent() throws Exception {
        MvcResult result = postJson("/api/v1/auth/request-otp", "{\"email\":\"nobody@example.com\"}");
        assertEquals(200, result.getResponse().getStatus());
        String message = objectMapper.readTree(result.getResponse().getContentAsString()).path("message").asText();
        assertTrue(message.toLowerCase().contains("if the account exists"));
        verify(emailService, never()).sendOtpVerificationEmail(anyString(), anyString(), anyString(), anyInt());
    }

    @Test
    void wrongOtpAttemptsPersistAndLockTheCode() throws Exception {
        String email = "otp.locked@example.com";
        assertEquals(200, postJson("/api/v1/auth/register",
                "{\"fullName\":\"Locked User\",\"email\":\"" + email + "\",\"phone\":\"+85512345691\",\"password\":\"Password1!\"}")
                .getResponse().getStatus());
        assertEquals(200, postJson("/api/v1/auth/request-otp", "{\"email\":\"" + email + "\"}").getResponse().getStatus());

        String code = lastOtpCode(email);
        String wrongCode = code.equals("000000") ? "999999" : "000000";

        for (int i = 0; i < 5; i++) {
            assertEquals(400, postJson("/api/v1/auth/verify-otp",
                    "{\"email\":\"" + email + "\",\"code\":\"" + wrongCode + "\"}").getResponse().getStatus());
        }

        // Attempts must survive each failed request (transaction commits the attempt count):
        // even the correct code is rejected once the limit is reached.
        assertEquals(400, postJson("/api/v1/auth/verify-otp",
                "{\"email\":\"" + email + "\",\"code\":\"" + code + "\"}").getResponse().getStatus());
        assertEquals(401, postJson("/api/v1/auth/login",
                "{\"email\":\"" + email + "\",\"password\":\"Password1!\"}").getResponse().getStatus());
    }

    @Test
    void verifyOtpForUnknownAccountReturnsBadRequest() throws Exception {
        assertEquals(400, postJson("/api/v1/auth/verify-otp",
                "{\"email\":\"nobody@example.com\",\"code\":\"123456\"}").getResponse().getStatus());
    }

    @Test
    void verifyOtpValidatesCodeFormat() throws Exception {
        mockMvc.perform(post("/api/v1/auth/verify-otp")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"someone@example.com\",\"code\":\"abc\"}"))
                .andExpect(status().isBadRequest());
    }

    private String lastOtpCode(String email) throws Exception {
        ArgumentCaptor<String> captor = ArgumentCaptor.forClass(String.class);
        verify(emailService, atLeastOnce()).sendOtpVerificationEmail(eq(email), anyString(), captor.capture(), anyInt());
        return captor.getValue();
    }

    private MvcResult postJson(String url, String body) throws Exception {
        return mockMvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(body)).andReturn();
    }
}
