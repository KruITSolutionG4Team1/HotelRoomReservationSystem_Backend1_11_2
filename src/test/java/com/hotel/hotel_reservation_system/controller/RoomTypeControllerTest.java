package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.room.CreateRoomTypeRequest;
import com.hotel.hotel_reservation_system.dto.request.room.RoomTypeImageRequest;
import com.hotel.hotel_reservation_system.dto.request.room.RoomTypeSearchRequest;
import com.hotel.hotel_reservation_system.dto.request.room.UpdateRoomTypeFacilitiesRequest;
import com.hotel.hotel_reservation_system.dto.request.room.UpdateRoomTypeRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomFacilityResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomTypeImageResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomTypeResponse;
import com.hotel.hotel_reservation_system.enums.RoomTypeCategory;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.GlobalExceptionHandler;
import com.hotel.hotel_reservation_system.security.JwtAuthenticationFilter;
import com.hotel.hotel_reservation_system.service.RoomTypeService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = RoomTypeController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class RoomTypeControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RoomTypeService roomTypeService;
    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    void createRoomTypeReturnsCreatedEnvelope() throws Exception {
        when(roomTypeService.create(any(CreateRoomTypeRequest.class))).thenReturn(sampleRoomType());

        mockMvc.perform(post("/api/v1/room-types")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Deluxe King",
                                  "category": "DELUXE",
                                  "description": "Spacious room",
                                  "basePrice": 120.00,
                                  "maxOccupancy": 2,
                                  "bedType": "King",
                                  "roomSize": 35.50,
                                  "active": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Room type created"))
                .andExpect(jsonPath("$.data.name").value("Deluxe King"))
                .andExpect(jsonPath("$.data.category").value("DELUXE"));
    }

    @Test
    void createRoomTypeValidationFailureReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/room-types")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "",
                                  "category": null,
                                  "basePrice": -1,
                                  "maxOccupancy": 0
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Validation failed"))
                .andExpect(jsonPath("$.errors.name").exists());
    }

    @Test
    void createRoomTypeRejectsRoomSizeBelowNine() throws Exception {
        mockMvc.perform(post("/api/v1/room-types")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Tiny Room",
                                  "category": "STANDARD",
                                  "basePrice": 100.00,
                                  "maxOccupancy": 2,
                                  "roomSize": 8.99
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errors.roomSize").exists());
    }

    @Test
    void createRoomTypeDuplicateReturnsConflict() throws Exception {
        when(roomTypeService.create(any(CreateRoomTypeRequest.class)))
                .thenThrow(new ConflictException("Room type name already exists"));

        mockMvc.perform(post("/api/v1/room-types")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Deluxe King",
                                  "category": "DELUXE",
                                  "basePrice": 120.00,
                                  "maxOccupancy": 2
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Room type name already exists"));
    }

    @Test
    void listRoomTypesReturnsPageEnvelope() throws Exception {
        PageResponse<RoomTypeResponse> page = PageResponse.from(
                new PageImpl<>(List.of(sampleRoomType()), PageRequest.of(0, 20), 1));
        when(roomTypeService.findAll(any(RoomTypeSearchRequest.class))).thenReturn(page);

        mockMvc.perform(get("/api/v1/room-types")
                        .param("page", "0")
                        .param("size", "20")
                        .param("active", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items[0].name").value("Deluxe King"))
                .andExpect(jsonPath("$.data.totalItems").value(1));
    }

    @Test
    void getRoomTypeReturnsDetail() throws Exception {
        when(roomTypeService.findById(1L)).thenReturn(sampleRoomType());

        mockMvc.perform(get("/api/v1/room-types/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.id").value(1))
                .andExpect(jsonPath("$.data.facilities[0].name").value("WiFi"));
    }

    @Test
    void updateRoomTypeReturnsUpdatedEnvelope() throws Exception {
        when(roomTypeService.update(eq(1L), any(UpdateRoomTypeRequest.class))).thenReturn(sampleRoomType());

        mockMvc.perform(put("/api/v1/room-types/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Deluxe King",
                                  "category": "DELUXE",
                                  "description": "Updated",
                                  "basePrice": 130.00,
                                  "maxOccupancy": 2,
                                  "bedType": "King",
                                  "roomSize": 35.50
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Room type updated"));
    }

    @Test
    void updateActiveReturnsUpdatedEnvelope() throws Exception {
        when(roomTypeService.updateActive(1L, false)).thenReturn(sampleRoomType());

        mockMvc.perform(patch("/api/v1/room-types/1/active")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Room type status updated"));
    }

    @Test
    void updateFacilitiesReturnsUpdatedEnvelope() throws Exception {
        when(roomTypeService.updateFacilities(eq(1L), any(UpdateRoomTypeFacilitiesRequest.class))).thenReturn(sampleRoomType());

        mockMvc.perform(put("/api/v1/room-types/1/facilities")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"facilityIds\":[1,2]}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Room type facilities updated"));
    }

    @Test
    void addImageReturnsCreatedEnvelope() throws Exception {
        when(roomTypeService.addImage(eq(1L), any(RoomTypeImageRequest.class))).thenReturn(sampleImage());

        mockMvc.perform(post("/api/v1/room-types/1/images")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "imageUrl": "https://cdn.example.com/room.jpg",
                                  "caption": "Main",
                                  "displayOrder": 0,
                                  "primary": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.imageUrl").value("https://cdn.example.com/room.jpg"));
    }

    @Test
    void updateImageReturnsUpdatedEnvelope() throws Exception {
        when(roomTypeService.updateImage(eq(1L), eq(10L), any(RoomTypeImageRequest.class))).thenReturn(sampleImage());

        mockMvc.perform(patch("/api/v1/room-types/1/images/10")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "imageUrl": "https://cdn.example.com/room.jpg",
                                  "caption": "Updated",
                                  "displayOrder": 1,
                                  "primary": false
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Room type image updated"));
    }

    @Test
    void deleteImageReturnsSuccessEnvelope() throws Exception {
        doNothing().when(roomTypeService).deleteImage(1L, 10L);

        mockMvc.perform(delete("/api/v1/room-types/1/images/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Room type image deleted"));
    }

    private RoomTypeResponse sampleRoomType() {
        return RoomTypeResponse.builder()
                .id(1L)
                .name("Deluxe King")
                .category(RoomTypeCategory.DELUXE)
                .description("Spacious room")
                .basePrice(new BigDecimal("120.00"))
                .maxOccupancy(2)
                .bedType("King")
                .roomSize(new BigDecimal("35.50"))
                .active(true)
                .facilities(List.of(RoomFacilityResponse.builder().id(1L).name("WiFi").icon("wifi").build()))
                .images(List.of(sampleImage()))
                .createdAt(LocalDateTime.of(2026, 1, 1, 0, 0))
                .updatedAt(null)
                .build();
    }

    private RoomTypeImageResponse sampleImage() {
        return RoomTypeImageResponse.builder()
                .id(10L)
                .imageUrl("https://cdn.example.com/room.jpg")
                .caption("Main")
                .displayOrder(0)
                .primary(true)
                .createdAt(LocalDateTime.of(2026, 1, 1, 0, 0))
                .build();
    }
}
