package com.hotel.hotel_reservation_system.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hotel.hotel_reservation_system.dto.request.reservation.CreateReservationRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationGuestRequest;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationResponse;
import com.hotel.hotel_reservation_system.exception.GlobalExceptionHandler;
import com.hotel.hotel_reservation_system.security.JwtAuthenticationFilter;
import com.hotel.hotel_reservation_system.service.ReservationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = FrontDeskController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class FrontDeskControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @MockitoBean
    private ReservationService reservationService;
    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    void createReservationReturnsCreatedReservation() throws Exception {
        ReservationResponse response = ReservationResponse.builder()
                .bookingReference("RS-20261224-FD000001")
                .build();
        when(reservationService.createForStaff(any())).thenReturn(response);

        mockMvc.perform(post("/api/v1/front-desk/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.message").value("Reservation created"))
                .andExpect(jsonPath("$.data.bookingReference").value("RS-20261224-FD000001"));
    }

    @Test
    void createReservationRejectsMissingGuest() throws Exception {
        CreateReservationRequest request = request();
        request.setGuest(null);

        mockMvc.perform(post("/api/v1/front-desk/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest());
    }

    @Test
    void createReservationRejectsMissingDates() throws Exception {
        CreateReservationRequest request = request();
        request.setCheckInDate(null);

        mockMvc.perform(post("/api/v1/front-desk/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Validation failed"));
    }

    private CreateReservationRequest request() {
        CreateReservationRequest request = new CreateReservationRequest();
        request.setRoomTypeId(1L);
        request.setCheckInDate(LocalDate.now(ZoneOffset.UTC).plusDays(1));
        request.setCheckOutDate(LocalDate.now(ZoneOffset.UTC).plusDays(3));
        request.setAdults(2);
        request.setChildren(0);
        request.setRoomQuantity(1);
        ReservationGuestRequest guest = new ReservationGuestRequest();
        guest.setFullName("Jane Doe");
        guest.setEmail("jane@example.com");
        guest.setPhone("+15551234567");
        request.setGuest(guest);
        return request;
    }
}
