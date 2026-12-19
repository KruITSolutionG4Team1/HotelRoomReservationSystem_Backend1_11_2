package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.service.AuthService;
import com.hotel.hotel_reservation_system.service.CustomerReservationService;
import com.hotel.hotel_reservation_system.service.FacilityService;
import com.hotel.hotel_reservation_system.service.NotificationService;
import com.hotel.hotel_reservation_system.service.ReviewService;
import com.hotel.hotel_reservation_system.service.RoomService;
import com.hotel.hotel_reservation_system.service.RoomTypeService;
import com.hotel.hotel_reservation_system.service.ServiceRequestService;
import com.hotel.hotel_reservation_system.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class SecurityIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private AuthService authService;
    @MockitoBean
    private UserService userService;
    @MockitoBean
    private RoomService roomService;
    @MockitoBean
    private RoomTypeService roomTypeService;
    @MockitoBean
    private FacilityService facilityService;
    @MockitoBean
    private CustomerReservationService customerReservationService;
    @MockitoBean
    private ServiceRequestService serviceRequestService;
    @MockitoBean
    private ReviewService reviewService;
    @MockitoBean
    private NotificationService notificationService;
    @MockitoBean
    private com.hotel.hotel_reservation_system.service.HotelService hotelService;

    @Test
    void meRequiresAuthentication() throws Exception {
        mockMvc.perform(get("/api/v1/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void staffEndpointRejectsAnonymous() throws Exception {
        mockMvc.perform(post("/api/v1/users/staff")
                        .contentType("application/json")
                        .content(validStaffBody()))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void staffEndpointRejectsCustomer() throws Exception {
        mockMvc.perform(post("/api/v1/users/staff")
                        .with(user(principal(UserRole.CUSTOMER)))
                        .contentType("application/json")
                        .content(validStaffBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void staffEndpointAllowsAdmin() throws Exception {
        mockMvc.perform(post("/api/v1/users/staff")
                        .with(user(principal(UserRole.ADMIN)))
                        .contentType("application/json")
                        .content(validStaffBody()))
                .andExpect(status().isOk());
    }

    @Test
    void businessEndpointRejectsAnonymous() throws Exception {
        mockMvc.perform(get("/api/v1/reservations"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void roomTypeWriteRejectsCustomer() throws Exception {
        mockMvc.perform(post("/api/v1/room-types")
                        .with(user(principal(UserRole.CUSTOMER)))
                        .contentType("application/json")
                        .content(validRoomTypeBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void roomTypeWriteAllowsAdmin() throws Exception {
        mockMvc.perform(post("/api/v1/room-types")
                        .with(user(principal(UserRole.ADMIN)))
                        .contentType("application/json")
                        .content(validRoomTypeBody()))
                .andExpect(status().isCreated());
    }

    @Test
    void roomCreateRejectsFrontDesk() throws Exception {
        mockMvc.perform(post("/api/v1/rooms")
                        .with(user(principal(UserRole.STAFF, StaffDuty.FRONT_DESK)))
                        .contentType("application/json")
                        .content(validRoomBody()))
                .andExpect(status().isForbidden());
    }

    @Test
    void roomReadAllowsFrontDesk() throws Exception {
        mockMvc.perform(get("/api/v1/rooms")
                        .with(user(principal(UserRole.STAFF, StaffDuty.FRONT_DESK))))
                .andExpect(status().isOk());
    }

    @Test
    void facilityWriteRejectsCustomer() throws Exception {
        mockMvc.perform(post("/api/v1/facilities")
                        .with(user(principal(UserRole.CUSTOMER)))
                        .contentType("application/json")
                        .content("{\"name\":\"WiFi\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    void facilityWriteAllowsAdmin() throws Exception {
        mockMvc.perform(post("/api/v1/facilities")
                        .with(user(principal(UserRole.ADMIN)))
                        .contentType("application/json")
                        .content("{\"name\":\"WiFi\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void customerProfileRejectsAnonymous() throws Exception {
        mockMvc.perform(get("/api/v1/me/profile"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void customerReservationsRejectsStaffRole() throws Exception {
        mockMvc.perform(get("/api/v1/me/reservations")
                        .with(user(principal(UserRole.STAFF, StaffDuty.FRONT_DESK))))
                .andExpect(status().isForbidden());
    }

    @Test
    void publicReviewsAllowAnonymous() throws Exception {
        mockMvc.perform(get("/api/v1/reviews/public"))
                .andExpect(status().isOk());
    }

    @Test
    void publicHotelProfileAllowsAnonymous() throws Exception {
        mockMvc.perform(get("/api/v1/hotel/public"))
                .andExpect(status().isOk());
    }

    @Test
    void adminHotelProfileRejectsAnonymous() throws Exception {
        mockMvc.perform(get("/api/v1/hotel/admin/profile"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void adminHotelProfileRejectsCustomer() throws Exception {
        mockMvc.perform(get("/api/v1/hotel/admin/profile")
                        .with(user(principal(UserRole.CUSTOMER))))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminHotelProfileAllowsAdmin() throws Exception {
        mockMvc.perform(get("/api/v1/hotel/admin/profile")
                        .with(user(principal(UserRole.ADMIN))))
                .andExpect(status().isOk());
    }

    @Test
    void notificationsRejectAnonymous() throws Exception {
        mockMvc.perform(get("/api/v1/notifications"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void staffReviewsRejectCustomer() throws Exception {
        mockMvc.perform(get("/api/v1/staff/reviews")
                        .with(user(principal(UserRole.CUSTOMER))))
                .andExpect(status().isForbidden());
    }

    @Test
    void staffReviewsAllowAdmin() throws Exception {
        mockMvc.perform(get("/api/v1/staff/reviews")
                        .with(user(principal(UserRole.ADMIN))))
                .andExpect(status().isOk());
    }

    @Test
    void reviewPublishRejectsCustomer() throws Exception {
        mockMvc.perform(post("/api/v1/staff/reviews/1/publish")
                        .with(user(principal(UserRole.CUSTOMER))))
                .andExpect(status().isForbidden());
    }

    private CustomUserDetails principal(UserRole role) {
        return principal(role, null);
    }

    private CustomUserDetails principal(UserRole role, StaffDuty duty) {
        User u = new User();
        u.setId(1L); u.setEmail("u@example.com"); u.setPasswordHash("pw");
        u.setRole(role); u.setStaffDuty(duty); u.setActive(true); u.setEmailVerified(true);
        return new CustomUserDetails(u);
    }

    private String validStaffBody() {
        return """
                {"fullName":"Front Desk","email":"frontdesk@example.com","phone":"+85512345679","password":"Password1!","role":"STAFF","staffDuty":"FRONT_DESK"}
                """;
    }

    private String validRoomTypeBody() {
        return """
                {"name":"Deluxe King","category":"DELUXE","basePrice":150.00,"maxOccupancy":2}
                """;
    }

    private String validRoomBody() {
        return """
                {"roomTypeId":1,"roomNumber":"101"}
                """;
    }

    @Test
    void staffServiceRequestsRejectCustomer() throws Exception {
        mockMvc.perform(get("/api/v1/staff/service-requests")
                        .with(user(principal(UserRole.CUSTOMER))))
                .andExpect(status().isForbidden());
    }

    @Test
    void staffServiceRequestsAllowFrontDesk() throws Exception {
        mockMvc.perform(get("/api/v1/staff/service-requests")
                        .with(user(principal(UserRole.STAFF, StaffDuty.FRONT_DESK))))
                .andExpect(status().isOk());
    }

    @Test
    void staffServiceRequestStartRejectsAnonymous() throws Exception {
        mockMvc.perform(post("/api/v1/staff/service-requests/1/start"))
                .andExpect(status().isUnauthorized());
    }
}
