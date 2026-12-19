package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.response.facility.FacilityResponse;
import com.hotel.hotel_reservation_system.dto.response.hotel.HotelImageResponse;
import com.hotel.hotel_reservation_system.dto.response.hotel.HotelResponse;
import com.hotel.hotel_reservation_system.dto.response.hotel.PublicHotelResponse;
import com.hotel.hotel_reservation_system.exception.GlobalExceptionHandler;
import com.hotel.hotel_reservation_system.security.JwtAuthenticationFilter;
import com.hotel.hotel_reservation_system.service.HotelService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = HotelController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class HotelControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private HotelService hotelService;
    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    void getPublicProfileReturnsHotelInfo() throws Exception {
        when(hotelService.getPublicProfile()).thenReturn(publicResponse());

        mockMvc.perform(get("/api/v1/hotel/public"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.hotelName").value("My Hotel"))
                .andExpect(jsonPath("$.data.facilities[0].name").value("WiFi"));
    }

    @Test
    void getPublicFacilitiesReturnsFacilities() throws Exception {
        when(hotelService.getPublicFacilities()).thenReturn(List.of(facility()));

        mockMvc.perform(get("/api/v1/hotel/public/facilities"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].name").value("WiFi"));
    }

    @Test
    void getPublicImagesReturnsImages() throws Exception {
        when(hotelService.getPublicImages()).thenReturn(List.of(image()));

        mockMvc.perform(get("/api/v1/hotel/public/images"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].imageUrl").value("https://example.com/hotel.jpg"));
    }

    @Test
    void getAdminProfileReturnsHotel() throws Exception {
        when(hotelService.getAdminProfile()).thenReturn(adminResponse());

        mockMvc.perform(get("/api/v1/hotel/admin/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.hotelName").value("My Hotel"));
    }

    @Test
    void updateProfileReturnsUpdatedHotel() throws Exception {
        when(hotelService.updateProfile(any())).thenReturn(adminResponse());

        mockMvc.perform(put("/api/v1/hotel/admin/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "hotelName": "My Hotel",
                                  "description": "Nice place",
                                  "address": "123 Main St",
                                  "city": "Phnom Penh",
                                  "country": "Cambodia",
                                  "phone": "+85512345678",
                                  "email": "hotel@example.com",
                                  "website": "https://example.com",
                                  "checkInTime": "14:00:00",
                                  "checkOutTime": "12:00:00",
                                  "taxRate": 10.00,
                                  "cancellationPolicy": "24 hours",
                                  "paymentPolicy": "Pay at hotel",
                                  "otherPolicies": "No pets",
                                  "logoUrl": "https://example.com/logo.png"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Hotel profile updated"))
                .andExpect(jsonPath("$.data.hotelName").value("My Hotel"));
    }

    @Test
    void updateProfileValidationFailureReturnsBadRequest() throws Exception {
        mockMvc.perform(put("/api/v1/hotel/admin/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"hotelName\":\"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors.hotelName").exists());
    }

    @Test
    void updateFacilitiesReturnsUpdatedHotel() throws Exception {
        when(hotelService.updateFacilities(any())).thenReturn(adminResponse());

        mockMvc.perform(put("/api/v1/hotel/admin/facilities")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facilityIds\":[1,2]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Hotel facilities updated"));
    }

    @Test
    void addImageReturnsCreated() throws Exception {
        when(hotelService.addImage(any())).thenReturn(image());

        mockMvc.perform(post("/api/v1/hotel/admin/images")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"imageUrl\":\"https://example.com/hotel.jpg\",\"caption\":\"Front\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.imageUrl").value("https://example.com/hotel.jpg"));
    }

    @Test
    void updateImageReturnsUpdated() throws Exception {
        when(hotelService.updateImage(eq(1L), any())).thenReturn(image());

        mockMvc.perform(put("/api/v1/hotel/admin/images/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"imageUrl\":\"https://example.com/hotel.jpg\",\"caption\":\"Front\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Hotel image updated"));
    }

    @Test
    void deleteImageReturnsSuccess() throws Exception {
        mockMvc.perform(delete("/api/v1/hotel/admin/images/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Hotel image deleted"));
    }

    private PublicHotelResponse publicResponse() {
        return PublicHotelResponse.builder()
                .hotelName("My Hotel")
                .description("Nice place")
                .phone("+85512345678")
                .email("hotel@example.com")
                .checkInTime(LocalTime.of(14, 0))
                .checkOutTime(LocalTime.of(12, 0))
                .facilities(List.of(facility()))
                .images(List.of(image()))
                .build();
    }

    private HotelResponse adminResponse() {
        return HotelResponse.builder()
                .id(1L)
                .hotelName("My Hotel")
                .facilities(List.of(facility()))
                .images(List.of(image()))
                .build();
    }

    private FacilityResponse facility() {
        return FacilityResponse.builder().id(1L).name("WiFi").active(true).build();
    }

    private HotelImageResponse image() {
        return HotelImageResponse.builder().id(1L).imageUrl("https://example.com/hotel.jpg").caption("Front").displayOrder(0).primary(true).build();
    }
}
