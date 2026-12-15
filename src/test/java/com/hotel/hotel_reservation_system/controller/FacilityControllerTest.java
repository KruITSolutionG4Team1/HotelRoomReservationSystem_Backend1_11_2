package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.response.facility.FacilityResponse;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.GlobalExceptionHandler;
import com.hotel.hotel_reservation_system.security.JwtAuthenticationFilter;
import com.hotel.hotel_reservation_system.service.FacilityService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = FacilityController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class FacilityControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private FacilityService facilityService;
    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    void listReturnsFacilities() throws Exception {
        when(facilityService.findAll(true, "wifi")).thenReturn(List.of(sample()));

        mockMvc.perform(get("/api/v1/facilities")
                        .param("active", "true")
                        .param("keyword", "wifi"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].name").value("WiFi"));
    }

    @Test
    void getByIdReturnsFacility() throws Exception {
        when(facilityService.findById(1L)).thenReturn(sample());

        mockMvc.perform(get("/api/v1/facilities/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1));
    }

    @Test
    void createReturnsCreated() throws Exception {
        when(facilityService.create(any())).thenReturn(sample());

        mockMvc.perform(post("/api/v1/facilities")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"WiFi\",\"icon\":\"wifi\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.name").value("WiFi"));
    }

    @Test
    void createValidationFailureReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/facilities")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.name").exists());
    }

    @Test
    void createDuplicateReturnsConflict() throws Exception {
        when(facilityService.create(any())).thenThrow(new ConflictException("Facility name already exists"));

        mockMvc.perform(post("/api/v1/facilities")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"WiFi\"}"))
                .andExpect(status().isConflict());
    }

    @Test
    void updateReturnsUpdated() throws Exception {
        when(facilityService.update(eq(1L), any())).thenReturn(sample());

        mockMvc.perform(put("/api/v1/facilities/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"WiFi\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(1));
    }

    @Test
    void updateActiveReturnsUpdated() throws Exception {
        when(facilityService.updateActive(1L, false)).thenReturn(sample());

        mockMvc.perform(patch("/api/v1/facilities/1/active")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true));
    }

    private FacilityResponse sample() {
        return FacilityResponse.builder()
                .id(1L)
                .name("WiFi")
                .description("High speed internet")
                .icon("wifi")
                .active(true)
                .build();
    }
}
