package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.room.CreateRoomRequest;
import com.hotel.hotel_reservation_system.dto.request.room.RoomSearchRequest;
import com.hotel.hotel_reservation_system.dto.request.room.UpdateRoomRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomDetailResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomStatusHistoryResponse;
import com.hotel.hotel_reservation_system.enums.RoomStatus;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.GlobalExceptionHandler;
import com.hotel.hotel_reservation_system.security.JwtAuthenticationFilter;
import com.hotel.hotel_reservation_system.service.RoomService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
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

@WebMvcTest(controllers = RoomController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class RoomControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RoomService roomService;
    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    void createRoomReturnsCreatedEnvelope() throws Exception {
        when(roomService.create(any(CreateRoomRequest.class))).thenReturn(sampleDetail());

        mockMvc.perform(post("/api/v1/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roomTypeId": 1,
                                  "roomNumber": "101",
                                  "floorNumber": 1,
                                  "notes": "Near elevator",
                                  "active": true
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Room created"))
                .andExpect(jsonPath("$.data.roomNumber").value("101"))
                .andExpect(jsonPath("$.data.status").value("READY"));
    }

    @Test
    void createRoomDuplicateReturnsConflict() throws Exception {
        when(roomService.create(any(CreateRoomRequest.class))).thenThrow(new ConflictException("Room number already exists"));

        mockMvc.perform(post("/api/v1/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roomTypeId": 1,
                                  "roomNumber": "101"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Room number already exists"));
    }

    @Test
    void createRoomValidationFailureReturnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/v1/rooms")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roomTypeId": null,
                                  "roomNumber": ""
                                }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Validation failed"));
    }

    @Test
    void listRoomsReturnsPageEnvelope() throws Exception {
        when(roomService.findAll(any(RoomSearchRequest.class))).thenReturn(
                PageResponse.from(new PageImpl<>(List.of(sampleResponse()), PageRequest.of(0, 20), 1)));

        mockMvc.perform(get("/api/v1/rooms")
                        .param("roomNumber", "10")
                        .param("status", "READY")
                        .param("active", "true"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items[0].roomNumber").value("101"))
                .andExpect(jsonPath("$.data.totalItems").value(1));
    }

    @Test
    void getRoomReturnsDetail() throws Exception {
        when(roomService.findById(1L)).thenReturn(sampleDetail());

        mockMvc.perform(get("/api/v1/rooms/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.roomTypeName").value("Deluxe King"));
    }

    @Test
    void updateRoomReturnsUpdatedEnvelope() throws Exception {
        when(roomService.update(eq(1L), any(UpdateRoomRequest.class))).thenReturn(sampleDetail());

        mockMvc.perform(put("/api/v1/rooms/1")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "roomNumber": "101",
                                  "floorNumber": 1,
                                  "notes": "Updated"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Room updated"));
    }

    @Test
    void assignRoomTypeReturnsUpdatedEnvelope() throws Exception {
        when(roomService.assignRoomType(1L, 2L)).thenReturn(sampleDetail());

        mockMvc.perform(patch("/api/v1/rooms/1/room-type")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomTypeId\":2}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Room type updated"));
    }

    @Test
    void updateActiveReturnsUpdatedEnvelope() throws Exception {
        when(roomService.updateActive(1L, false)).thenReturn(sampleDetail());

        mockMvc.perform(patch("/api/v1/rooms/1/active")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Room active status updated"));
    }

    @Test
    void updateStatusReturnsUpdatedEnvelope() throws Exception {
        when(roomService.updateStatus(1L, RoomStatus.CLEANING, "Guest checked out")).thenReturn(sampleDetail());

        mockMvc.perform(patch("/api/v1/rooms/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "CLEANING",
                                  "reason": "Guest checked out"
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Room status updated"));
    }

    @Test
    void updateStatusInvalidTransitionReturnsConflict() throws Exception {
        when(roomService.updateStatus(eq(1L), eq(RoomStatus.OCCUPIED), any()))
                .thenThrow(new ConflictException("Room must be READY before it can be assigned for check-in"));

        mockMvc.perform(patch("/api/v1/rooms/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "OCCUPIED",
                                  "reason": "Check in"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Room must be READY before it can be assigned for check-in"));
    }

    @Test
    void updateStatusOptimisticLockReturnsConflict() throws Exception {
        when(roomService.updateStatus(eq(1L), eq(RoomStatus.CLEANING), any()))
                .thenThrow(new OptimisticLockingFailureException("stale"));

        mockMvc.perform(patch("/api/v1/rooms/1/status")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "status": "CLEANING",
                                  "reason": "Turn over"
                                }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.message").value("Resource was modified by another user, refresh and retry"));
    }

    @Test
    void getStatusHistoryReturnsList() throws Exception {
        when(roomService.getStatusHistory(1L)).thenReturn(List.of(
                RoomStatusHistoryResponse.builder()
                        .id(5L)
                        .roomId(1L)
                        .previousStatus(RoomStatus.READY)
                        .newStatus(RoomStatus.OCCUPIED)
                        .reason("Check in")
                        .createdAt(LocalDateTime.of(2026, 1, 1, 10, 0))
                        .build()));

        mockMvc.perform(get("/api/v1/rooms/1/status-history"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].newStatus").value("OCCUPIED"));
    }

    private RoomDetailResponse sampleDetail() {
        return RoomDetailResponse.builder()
                .id(1L)
                .roomTypeId(1L)
                .roomTypeName("Deluxe King")
                .roomNumber("101")
                .floorNumber(1)
                .status(RoomStatus.READY)
                .active(true)
                .notes("Near elevator")
                .createdAt(LocalDateTime.of(2026, 1, 1, 0, 0))
                .updatedAt(null)
                .build();
    }

    private RoomResponse sampleResponse() {
        return RoomResponse.builder()
                .id(1L)
                .roomTypeId(1L)
                .roomTypeName("Deluxe King")
                .roomNumber("101")
                .floorNumber(1)
                .status(RoomStatus.READY)
                .active(true)
                .notes("Near elevator")
                .createdAt(LocalDateTime.of(2026, 1, 1, 0, 0))
                .updatedAt(null)
                .build();
    }
}
