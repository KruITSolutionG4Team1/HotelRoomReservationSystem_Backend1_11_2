package com.hotel.hotel_reservation_system.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hotel.hotel_reservation_system.dto.request.reservation.CreateReservationRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationGuestRequest;
import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationQuoteRequest;
import com.hotel.hotel_reservation_system.dto.response.reservation.PriceBreakdownResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationDetailResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationQuoteResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.ReservationResponse;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskCheckInResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskCheckOutResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskReservationSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.FrontDeskStayResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomResponse;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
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
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(controllers = ReservationController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class ReservationControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @MockitoBean
    private ReservationService reservationService;
    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    void quoteReturnsPriceBreakdown() throws Exception {
        LocalDate checkInDate = LocalDate.now(ZoneOffset.UTC).plusDays(1);
        LocalDate checkOutDate = checkInDate.plusDays(2);
        when(reservationService.quote(any(ReservationQuoteRequest.class))).thenReturn(
                ReservationQuoteResponse.builder()
                        .roomTypeId(1L)
                        .checkInDate(checkInDate)
                        .checkOutDate(checkOutDate)
                        .adults(2)
                        .children(0)
                        .roomQuantity(1)
                        .availableRooms(4)
                        .price(price())
                        .build()
        );

        mockMvc.perform(post("/api/v1/reservations/quote")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(quoteRequest())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.availableRooms").value(4))
                .andExpect(jsonPath("$.data.price.totalAmount").value(220.00));
    }

    @Test
    void createReturnsCreatedEnvelope() throws Exception {
        when(reservationService.create(any(CreateReservationRequest.class))).thenReturn(
                ReservationResponse.builder()
                        .bookingReference("RS-20261215-ABC12345")
                        .status(ReservationStatus.PENDING)
                        .build()
        );

        mockMvc.perform(post("/api/v1/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createRequest())))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("Reservation created"))
                .andExpect(jsonPath("$.data.bookingReference").value("RS-20261215-ABC12345"));
    }

    @Test
    void createRejectsInvalidRequest() throws Exception {
        mockMvc.perform(post("/api/v1/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void findByReferenceReturnsReservationDetail() throws Exception {
        when(reservationService.findByReference(eq("RS-20261215-ABC12345"))).thenReturn(
                ReservationDetailResponse.builder()
                        .bookingReference("RS-20261215-ABC12345")
                        .status(ReservationStatus.PENDING)
                        .build()
        );

        mockMvc.perform(get("/api/v1/reservations/RS-20261215-ABC12345"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookingReference").value("RS-20261215-ABC12345"))
                .andExpect(jsonPath("$.data.status").value("PENDING"));
    }

    @Test
    void confirmCancelAndCheckInEndpointsReturnUpdatedDetail() throws Exception {
        String reference = "RS-20261215-ABC12345";
        ReservationDetailResponse detail = ReservationDetailResponse.builder()
                .bookingReference(reference)
                .status(ReservationStatus.CONFIRMED)
                .build();
        when(reservationService.confirm(eq(reference))).thenReturn(detail);
        when(reservationService.cancel(eq(reference))).thenReturn(detail);
        when(reservationService.checkIn(eq(reference), any())).thenReturn(
                FrontDeskCheckInResponse.builder().reservation(detail).build());
        when(reservationService.checkOut(eq(reference), any())).thenReturn(
                FrontDeskCheckOutResponse.builder().reservation(detail).build());
        when(reservationService.complete(eq(reference))).thenReturn(detail);

        mockMvc.perform(post("/api/v1/reservations/{reference}/confirm", reference))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookingReference").value(reference));

        mockMvc.perform(post("/api/v1/reservations/{reference}/cancel", reference))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookingReference").value(reference));

        mockMvc.perform(post("/api/v1/reservations/{reference}/check-in", reference))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reservation.bookingReference").value(reference));

        mockMvc.perform(post("/api/v1/reservations/{reference}/check-out", reference))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Guest checked out"));

        mockMvc.perform(post("/api/v1/reservations/{reference}/complete", reference))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("Reservation completed"));
    }

    @Test
    void createRejectsExcessiveGuestCount() throws Exception {
        CreateReservationRequest request = createRequest();
        request.setAdults(13);

        mockMvc.perform(post("/api/v1/reservations")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(request)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    private ReservationQuoteRequest quoteRequest() {
        ReservationQuoteRequest request = new ReservationQuoteRequest();
        request.setRoomTypeId(1L);
        request.setCheckInDate(LocalDate.now(ZoneOffset.UTC).plusDays(1));
        request.setCheckOutDate(LocalDate.now(ZoneOffset.UTC).plusDays(3));
        request.setAdults(2);
        request.setChildren(0);
        request.setRoomQuantity(1);
        return request;
    }

    private CreateReservationRequest createRequest() {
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

    private PriceBreakdownResponse price() {
        return PriceBreakdownResponse.builder()
                .nights(2)
                .rooms(1)
                .nightlyRate(new BigDecimal("100.00"))
                .subtotal(new BigDecimal("200.00"))
                .additionalFees(BigDecimal.ZERO)
                .discountAmount(BigDecimal.ZERO)
                .taxRate(new BigDecimal("0.10"))
                .taxAmount(new BigDecimal("20.00"))
                .totalAmount(new BigDecimal("220.00"))
                .currency("USD")
                .build();
    }


    @Test
    void searchReturnsPagedReservations() throws Exception {
        when(reservationService.searchFrontDesk(any())).thenReturn(PageResponse.from(
                new org.springframework.data.domain.PageImpl<>(
                        List.of(FrontDeskReservationSummaryResponse.builder()
                                .bookingReference("RS-20261215-ABC12345")
                                .status(ReservationStatus.CONFIRMED)
                                .primaryGuestName("Jane Doe")
                                .build()),
                        org.springframework.data.domain.PageRequest.of(0, 20),
                        1
                )
        ));

        mockMvc.perform(get("/api/v1/reservations")
                        .param("bookingReference", "RS-20261215")
                        .param("status", "CONFIRMED")
                        .param("guestName", "Jane"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items[0].bookingReference").value("RS-20261215-ABC12345"))
                .andExpect(jsonPath("$.data.items[0].primaryGuestName").value("Jane Doe"));

        verify(reservationService).searchFrontDesk(any());
    }

    @Test
        void arrivalsReturnsPagedReservations() throws Exception {
        when(reservationService.getExpectedArrivals(any())).thenReturn(PageResponse.from(
                new org.springframework.data.domain.PageImpl<>(
                        List.of(FrontDeskReservationSummaryResponse.builder().bookingReference("RS-1").status(ReservationStatus.CONFIRMED).build()),
                        org.springframework.data.domain.PageRequest.of(0, 20), 1)));

        mockMvc.perform(get("/api/v1/reservations/arrivals").param("date", "2026-12-25"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].bookingReference").value("RS-1"));
    }

    @Test
    void inHouseReturnsPagedReservations() throws Exception {
        when(reservationService.getActiveStays(any())).thenReturn(PageResponse.from(
                new org.springframework.data.domain.PageImpl<>(
                        List.of(FrontDeskReservationSummaryResponse.builder().bookingReference("RS-2").status(ReservationStatus.CHECKED_IN).build()),
                        org.springframework.data.domain.PageRequest.of(0, 20), 1)));

        mockMvc.perform(get("/api/v1/reservations/in-house"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].status").value("CHECKED_IN"));
    }


    @Test
    void frontDeskRoomAssignmentEndpointsWork() throws Exception {
        String reference = "RS-20261215-ABC12345";
        FrontDeskStayResponse stay = FrontDeskStayResponse.builder()
                .stayId(3L)
                .bookingReference(reference)
                .room(RoomResponse.builder().id(7L).roomNumber("101").build())
                .build();
        when(reservationService.getAssignableRooms(any())).thenReturn(PageResponse.from(
                new org.springframework.data.domain.PageImpl<>(
                        List.of(RoomResponse.builder().id(7L).roomNumber("101").build()),
                        org.springframework.data.domain.PageRequest.of(0, 20), 1)));
        when(reservationService.assignRoom(eq(reference), any())).thenReturn(stay);
        when(reservationService.getStay(eq(reference))).thenReturn(stay);

        mockMvc.perform(get("/api/v1/reservations/available-rooms").param("roomTypeId", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].roomNumber").value("101"));

        mockMvc.perform(post("/api/v1/reservations/{reference}/assign-room", reference)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"roomId\":7}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.room.id").value(7));

        mockMvc.perform(get("/api/v1/reservations/{reference}/stay", reference))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookingReference").value(reference));
    }

    @Test
    void assignRoomRejectsMissingRoomId() throws Exception {
        mockMvc.perform(post("/api/v1/reservations/{reference}/assign-room", "RS-TEST")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest());
    }
}
