package com.hotel.hotel_reservation_system.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hotel.hotel_reservation_system.dto.request.reservation.UpdateReservationRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.notification.NotificationResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.BookingCancellationResultResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.BookingModificationResultResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.MyReservationDetailResponse;
import com.hotel.hotel_reservation_system.dto.response.review.PublicReviewResponse;
import com.hotel.hotel_reservation_system.dto.response.user.MyProfileResponse;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.exception.GlobalExceptionHandler;
import com.hotel.hotel_reservation_system.security.JwtAuthenticationFilter;
import com.hotel.hotel_reservation_system.service.CustomerReservationService;
import com.hotel.hotel_reservation_system.service.NotificationService;
import com.hotel.hotel_reservation_system.service.ReviewService;
import com.hotel.hotel_reservation_system.service.ServiceRequestService;
import com.hotel.hotel_reservation_system.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.web.config.EnableSpringDataWebSupport;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDate;
import java.time.ZoneOffset;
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

@WebMvcTest(controllers = {
        CustomerProfileController.class,
        CustomerReservationController.class,
        ServiceRequestController.class,
        ReviewController.class,
        NotificationController.class
})
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
@EnableSpringDataWebSupport
class CustomerFeatureControllerTest {

    @Autowired
    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS);

    @MockitoBean
    private UserService userService;
    @MockitoBean
    private CustomerReservationService customerReservationService;
    @MockitoBean
    private ServiceRequestService serviceRequestService;
    @MockitoBean
    private ReviewService reviewService;
    @MockitoBean
    private NotificationService notificationService;
    @MockitoBean
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    @Test
    void profileEndpointsReturnCurrentCustomerProfile() throws Exception {
        when(userService.getMyProfile()).thenReturn(MyProfileResponse.builder()
                .id(7L)
                .fullName("Jane Doe")
                .build());

        mockMvc.perform(get("/api/v1/me/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.fullName").value("Jane Doe"));

        mockMvc.perform(put("/api/v1/me/profile")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void reservationDetailEndpointReturnsOwnReservation() throws Exception {
        when(customerReservationService.getMyReservation("RS-TEST"))
                .thenReturn(MyReservationDetailResponse.builder()
                        .bookingReference("RS-TEST")
                        .status(ReservationStatus.CONFIRMED)
                        .build());

        mockMvc.perform(get("/api/v1/me/reservations/RS-TEST"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.bookingReference").value("RS-TEST"))
                .andExpect(jsonPath("$.data.status").value("CONFIRMED"));
    }

    @Test
    void reservationModificationPreviewReturnsClearResult() throws Exception {
        when(customerReservationService.previewModification(eq("RS-TEST"), any(UpdateReservationRequest.class)))
                .thenReturn(BookingModificationResultResponse.builder()
                        .bookingReference("RS-TEST")
                        .eligible(true)
                        .applied(false)
                        .message("Modification is eligible. Confirm to apply changes.")
                        .build());

        mockMvc.perform(post("/api/v1/me/reservations/RS-TEST/modification-preview")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(modificationRequest())))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.eligible").value(true))
                .andExpect(jsonPath("$.data.applied").value(false));
    }

    @Test
    void reservationCancelEndpointReturnsCanceledReservation() throws Exception {
        MyReservationDetailResponse reservation = MyReservationDetailResponse.builder()
                .bookingReference("RS-TEST")
                .status(ReservationStatus.CANCELED)
                .build();
        when(customerReservationService.cancelMyReservation(eq("RS-TEST"), any()))
                .thenReturn(BookingCancellationResultResponse.builder()
                        .bookingReference("RS-TEST")
                        .applied(true)
                        .status(ReservationStatus.CANCELED)
                        .message("Reservation canceled successfully.")
                        .reservation(reservation)
                        .build());

        mockMvc.perform(post("/api/v1/me/reservations/RS-TEST/cancel"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("CANCELED"))
                .andExpect(jsonPath("$.data.reservation.bookingReference").value("RS-TEST"));
    }

    @Test
    void serviceRequestCreateRejectsInvalidPayload() throws Exception {
        mockMvc.perform(post("/api/v1/service-requests")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false));
    }

    @Test
    void publicReviewsEndpointReturnsPublishedReviews() throws Exception {
        PageResponse<PublicReviewResponse> page = PageResponse.from(
                new PageImpl<>(List.of(PublicReviewResponse.builder().id(1L).rating(5).build()), PageRequest.of(0, 10), 1)
        );
        when(reviewService.getPublicReviews(any())).thenReturn(page);

        mockMvc.perform(get("/api/v1/reviews/public"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[0].rating").value(5));
    }

    @Test
    void notificationMarkAsReadEndpointReturnsUpdatedNotification() throws Exception {
        when(notificationService.markAsRead(1L)).thenReturn(NotificationResponse.builder()
                .id(1L)
                .read(true)
                .build());

        mockMvc.perform(patch("/api/v1/notifications/1/read"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.read").value(true));
    }

    private UpdateReservationRequest modificationRequest() {
        UpdateReservationRequest request = new UpdateReservationRequest();
        request.setCheckInDate(LocalDate.now(ZoneOffset.UTC).plusDays(2));
        request.setCheckOutDate(LocalDate.now(ZoneOffset.UTC).plusDays(4));
        request.setAdults(2);
        request.setChildren(0);
        request.setRoomQuantity(1);
        request.setReason("Date change");
        return request;
    }
}
