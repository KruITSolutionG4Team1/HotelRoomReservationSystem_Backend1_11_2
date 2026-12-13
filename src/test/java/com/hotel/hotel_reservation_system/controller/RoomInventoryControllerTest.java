package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.response.room.AvailableRoomResponse;
import com.hotel.hotel_reservation_system.enums.RoomStatus;
import com.hotel.hotel_reservation_system.exception.GlobalExceptionHandler;
import com.hotel.hotel_reservation_system.security.JwtAuthenticationFilter;
import com.hotel.hotel_reservation_system.service.RoomService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = RoomInventoryController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class RoomInventoryControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private RoomService roomService;
    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    void getInventoryReturnsSummary() throws Exception {
        when(roomService.getInventory(1L, RoomStatus.READY)).thenReturn(List.of(sampleInventory()));

        mockMvc.perform(get("/api/v1/room-inventory")
                        .param("roomTypeId", "1")
                        .param("status", "READY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].roomTypeName").value("Deluxe King"))
                .andExpect(jsonPath("$.data[0].totalRooms").value(10))
                .andExpect(jsonPath("$.data[0].activeRooms").value(8))
                .andExpect(jsonPath("$.data[0].inactiveRooms").value(2))
                .andExpect(jsonPath("$.data[0].readyRooms").value(3));
    }

    @Test
    void getInventoryByRoomTypeReturnsSummary() throws Exception {
        when(roomService.getInventory(1L, null)).thenReturn(List.of(sampleInventory()));

        mockMvc.perform(get("/api/v1/room-inventory/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data[0].roomTypeId").value(1))
                .andExpect(jsonPath("$.data[0].maintenanceRooms").value(0));
    }

    private AvailableRoomResponse sampleInventory() {
        return AvailableRoomResponse.builder()
                .roomTypeId(1L)
                .roomTypeName("Deluxe King")
                .roomTypeActive(true)
                .totalRooms(10)
                .activeRooms(8)
                .inactiveRooms(2)
                .readyRooms(3)
                .occupiedRooms(4)
                .dirtyRooms(1)
                .cleaningRooms(0)
                .maintenanceRooms(0)
                .build();
    }
}
