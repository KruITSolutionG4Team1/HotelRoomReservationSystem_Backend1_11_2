package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.JwtService;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties =
        "spring.datasource.url=jdbc:h2:mem:token_security;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
@AutoConfigureMockMvc
class TokenSecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JwtService jwtService;
    @Autowired
    private UserRepository userRepository;

    @Value("${app.jwt.secret}")
    private String jwtSecret;

    @AfterEach
    void cleanup() {
        userRepository.deleteAll();
    }

    @Test
    void validTokenAllowsAccess() throws Exception {
        User user = user(true);
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + tokenFor(user.getEmail(), hoursAgo(0), hoursAgo(2), signingKey())))
                .andExpect(status().isOk());
    }

    @Test
    void expiredTokenIsRejected() throws Exception {
        User user = user(true);
        String expired = tokenFor(user.getEmail(), hoursAgo(-3), hoursAgo(-2), signingKey());

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + expired))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void malformedTokenIsRejected() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer not-a-jwt-at-all"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer "))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ4In0"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenSignedWithWrongKeyIsRejected() throws Exception {
        User user = user(true);
        SecretKey wrongKey = Keys.hmacShaKeyFor(
                Decoders.BASE64.decode("YWJjZGVmZ2hpamtsbW5vcHFyc3R1dnd4eXphYmNkZWY="));
        String forged = tokenFor(user.getEmail(), hoursAgo(0), hoursAgo(2), wrongKey);

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + forged))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenForUnknownSubjectIsRejected() throws Exception {
        String token = tokenFor("ghost-" + UUID.randomUUID() + "@example.com",
                hoursAgo(0), hoursAgo(2), signingKey());

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void tokenForDisabledUserIsRejected() throws Exception {
        User user = user(false);
        String token = tokenFor(user.getEmail(), hoursAgo(0), hoursAgo(2), signingKey());

        mockMvc.perform(get("/api/v1/auth/me")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isUnauthorized());
    }

    private SecretKey signingKey() {
        byte[] keyBytes;
        try {
            keyBytes = Decoders.BASE64.decode(jwtSecret);
        } catch (RuntimeException e) {
            keyBytes = jwtSecret.getBytes(StandardCharsets.UTF_8);
        }
        return Keys.hmacShaKeyFor(keyBytes);
    }

    private String tokenFor(String subject, Date issuedAt, Date expiration, SecretKey key) {
        return Jwts.builder()
                .subject(subject)
                .issuedAt(issuedAt)
                .expiration(expiration)
                .signWith(key)
                .compact();
    }

    private Date hoursAgo(int negativeHours) {
        return new Date(System.currentTimeMillis() + negativeHours * 3_600_000L);
    }

    private User user(boolean active) {
        User user = new User();
        user.setFullName("Token Security");
        user.setEmail("token-" + UUID.randomUUID() + "@example.com");
        user.setPhone("+85512345678");
        user.setPasswordHash("encoded");
        user.setRole(UserRole.STAFF);
        user.setStaffDuty(StaffDuty.FRONT_DESK);
        user.setActive(active);
        user.setEmailVerified(true);
        return userRepository.save(user);
    }
}
