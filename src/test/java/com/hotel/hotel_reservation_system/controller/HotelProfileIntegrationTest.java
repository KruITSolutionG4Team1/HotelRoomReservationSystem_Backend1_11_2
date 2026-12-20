package com.hotel.hotel_reservation_system.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.model.Facility;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.AuditLogRepository;
import com.hotel.hotel_reservation_system.repository.FacilityRepository;
import com.hotel.hotel_reservation_system.repository.HotelPhotoRepository;
import com.hotel.hotel_reservation_system.repository.HotelRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.security.JwtService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:hotel_profile_it;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE"
})
@AutoConfigureMockMvc
class HotelProfileIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Autowired
    private JwtService jwtService;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private HotelRepository hotelRepository;
    @Autowired
    private FacilityRepository facilityRepository;
    @Autowired
    private HotelPhotoRepository hotelPhotoRepository;
    @Autowired
    private AuditLogRepository auditLogRepository;

    @Test
    void publicProfileAvailableAndAdminCanManageProfileFacilitiesAndImages() throws Exception {
        User admin = user("hotel-admin", UserRole.ADMIN);
        String adminToken = token(admin);
        Facility facility = facility("WiFi");

        mockMvc.perform(get("/api/v1/hotel/public"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.hotelName").isNotEmpty());

        mockMvc.perform(put("/api/v1/hotel/admin/profile")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "hotelName": "Riverside Hotel",
                                  "description": "Comfort stay",
                                  "address": "123 River Rd",
                                  "city": "Phnom Penh",
                                  "country": "Cambodia",
                                  "phone": "+85512345678",
                                  "email": "info@example.com",
                                  "website": "https://example.com",
                                  "checkInTime": "14:00:00",
                                  "checkOutTime": "12:00:00",
                                  "taxRate": 10.00,
                                  "cancellationPolicy": "24 hours",
                                  "paymentPolicy": "Pay at hotel",
                                  "otherPolicies": "No smoking",
                                  "logoUrl": "https://example.com/logo.png"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hotelName").value("Riverside Hotel"))
                .andExpect(jsonPath("$.data.email").value("info@example.com"));

        mockMvc.perform(put("/api/v1/hotel/admin/facilities")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facilityIds\":[" + facility.getId() + "]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.facilities[0].name").value("WiFi"));

        MvcResult imageResult = mockMvc.perform(post("/api/v1/hotel/admin/images")
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"imageUrl":"https://example.com/hotel.jpg","caption":"Front","displayOrder":1,"primary":true}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.imageUrl").value("https://example.com/hotel.jpg"))
                .andReturn();
        long imageId = json(imageResult).path("data").path("id").asLong();

        mockMvc.perform(put("/api/v1/hotel/admin/images/" + imageId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"imageUrl":"https://example.com/hotel-2.jpg","caption":"Lobby","displayOrder":2,"primary":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.caption").value("Lobby"));

        mockMvc.perform(get("/api/v1/hotel/public"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hotelName").value("Riverside Hotel"))
                .andExpect(jsonPath("$.data.facilities[0].name").value("WiFi"))
                .andExpect(jsonPath("$.data.images[0].imageUrl").value("https://example.com/hotel-2.jpg"));

        mockMvc.perform(delete("/api/v1/hotel/admin/images/" + imageId)
                        .header(HttpHeaders.AUTHORIZATION, bearer(adminToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Hotel image deleted"));

        assertThat(hotelRepository.findFirstBySingletonKeyOrderByIdAsc(1)).isPresent();
        assertThat(hotelPhotoRepository.findAll()).isEmpty();
        assertThat(auditLogRepository.count()).isGreaterThanOrEqualTo(3);
    }

    @Test
    void adminRoutesRejectInvalidImageUrlAndAnonymous() throws Exception {
        User admin = user("hotel-admin-2", UserRole.ADMIN);

        mockMvc.perform(put("/api/v1/hotel/admin/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"hotelName\":\"X\"}"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(put("/api/v1/hotel/admin/profile")
                        .header(HttpHeaders.AUTHORIZATION, bearer(token(admin)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"hotelName\":\"X\",\"logoUrl\":\"ftp://example.com/logo.png\"}"))
                .andExpect(status().isBadRequest());
    }

    private Facility facility(String name) {
        Facility f = new Facility();
        f.setName(name);
        f.setActive(true);
        return facilityRepository.save(f);
    }

    private User user(String prefix, UserRole role) {
        User user = new User();
        user.setFullName(prefix);
        user.setEmail(prefix + "+" + UUID.randomUUID() + "@example.com");
        user.setPhone("+8551" + Math.abs(UUID.randomUUID().getMostSignificantBits() % 10000000));
        user.setPasswordHash(passwordEncoder.encode("password123"));
        user.setRole(role);
        user.setEmailVerified(true);
        return userRepository.save(user);
    }

    private String token(User user) {
        CustomUserDetails principal = new CustomUserDetails(user);
        return jwtService.generateAccessToken(principal, Map.of("role", principal.getRole().name()));
    }

    private String bearer(String token) {
        return "Bearer " + token;
    }

    private JsonNode json(MvcResult result) throws Exception {
        return objectMapper.readTree(result.getResponse().getContentAsString());
    }
}
