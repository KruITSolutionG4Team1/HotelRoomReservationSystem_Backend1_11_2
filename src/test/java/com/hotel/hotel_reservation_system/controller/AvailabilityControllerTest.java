package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.availability.AvailabilitySearchRequest;
import com.hotel.hotel_reservation_system.dto.response.availability.AvailabilityInfoResponse;
import com.hotel.hotel_reservation_system.dto.response.availability.AvailabilitySearchResponse;
import com.hotel.hotel_reservation_system.exception.GlobalExceptionHandler;
import com.hotel.hotel_reservation_system.security.JwtAuthenticationFilter;
import com.hotel.hotel_reservation_system.service.AvailabilityService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = AvailabilityController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class AvailabilityControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AvailabilityService availabilityService;
    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    void searchReturnsAvailability() throws Exception {
        LocalDate checkInDate = LocalDate.now(ZoneOffset.UTC).plusDays(1);
        LocalDate checkOutDate = checkInDate.plusDays(2);
        when(availabilityService.search(any(AvailabilitySearchRequest.class))).thenReturn(
                AvailabilitySearchResponse.builder()
                        .checkInDate(checkInDate)
                        .checkOutDate(checkOutDate)
                        .adults(2)
                        .children(0)
                        .requestedRooms(1)
                        .totalNights(2)
                        .roomTypes(List.of())
                        .build()
        );

        mockMvc.perform(get("/api/v1/availability/search")
                        .param("checkInDate", checkInDate.toString())
                        .param("checkOutDate", checkOutDate.toString())
                        .param("adults", "2")
                        .param("children", "0")
                        .param("roomQuantity", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.totalNights").value(2));
    }

    @Test
    void searchRejectsMissingDates() throws Exception {
        mockMvc.perform(get("/api/v1/availability/search")
                        .param("adults", "2")
                        .param("roomQuantity", "1"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void getAvailabilityReturnsRoomTypeSummary() throws Exception {
        LocalDate checkInDate = LocalDate.now(ZoneOffset.UTC).plusDays(1);
        LocalDate checkOutDate = checkInDate.plusDays(2);
        when(availabilityService.getAvailability(eq(1L), eq(checkInDate), eq(checkOutDate))).thenReturn(
                AvailabilityInfoResponse.builder()
                        .roomTypeId(1L)
                        .checkInDate(checkInDate)
                        .checkOutDate(checkOutDate)
                        .eligibleRooms(5)
                        .blockingRoomQuantity(2)
                        .availableRooms(3)
                        .build()
        );

        mockMvc.perform(get("/api/v1/availability/room-types/1")
                        .param("checkInDate", checkInDate.toString())
                        .param("checkOutDate", checkOutDate.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.roomTypeId").value(1))
                .andExpect(jsonPath("$.data.availableRooms").value(3));
    }
}
