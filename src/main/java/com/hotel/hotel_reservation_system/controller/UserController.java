package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.user.CreateHotelAdminRequest;
import com.hotel.hotel_reservation_system.dto.request.user.CreateStaffRequest;
import com.hotel.hotel_reservation_system.dto.request.user.UpdateHotelAdminRequest;
import com.hotel.hotel_reservation_system.dto.request.user.UpdateStaffActiveRequest;
import com.hotel.hotel_reservation_system.dto.request.user.UpdateStaffRequest;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.user.UserResponse;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
@Tag(name = "Staff Management", description = "Hotel admin staff account management")
public class UserController {

    private final UserService userService;

    @Operation(summary = "Create a staff account (STAFF role requires staffDuty)")
    @PostMapping("/staff")
    public ApiResponse<UserResponse> createStaff(@Valid @RequestBody CreateStaffRequest request) {
        return ApiResponse.success(userService.createStaff(request));
    }

    @Operation(summary = "List staff accounts with optional filters")
    @GetMapping("/staff")
    public ApiResponse<PageResponse<UserResponse>> getStaff(
            @RequestParam(required = false) UserRole role,
            @RequestParam(required = false) StaffDuty staffDuty,
            @RequestParam(required = false) Boolean active,
            @RequestParam(required = false) String search,
            Pageable pageable
    ) {
        return ApiResponse.success(userService.getStaff(role, staffDuty, active, search, pageable));
    }

    @Operation(summary = "Get a staff account by id")
    @GetMapping("/staff/{userId}")
    public ApiResponse<UserResponse> getStaffById(@PathVariable Long userId) {
        return ApiResponse.success(userService.getStaffById(userId));
    }

    @Operation(summary = "Update staff information and/or assign duty")
    @PatchMapping("/staff/{userId}")
    public ApiResponse<UserResponse> updateStaff(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateStaffRequest request
    ) {
        return ApiResponse.success("Staff account updated", userService.updateStaff(userId, request));
    }

    @Operation(summary = "Activate or deactivate a staff account")
    @PatchMapping("/staff/{userId}/active")
    public ApiResponse<UserResponse> updateStaffActive(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateStaffActiveRequest request
    ) {
        return ApiResponse.success("Staff account updated", userService.updateStaffActive(userId, request));
    }

    @Operation(summary = "Trigger password-reset email for a staff account")
    @PostMapping("/staff/{userId}/password-reset")
    public ApiResponse<Void> requestStaffPasswordReset(@PathVariable Long userId) {
        userService.requestStaffPasswordReset(userId);
        return ApiResponse.success("Password reset email sent", null);
    }

    @Operation(summary = "List hotel admin accounts", description = "Requires SUPER_ADMIN.")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @GetMapping("/hotel-admins")
    public ApiResponse<PageResponse<UserResponse>> getHotelAdmins(
            @RequestParam(required = false) Boolean active,
            Pageable pageable
    ) {
        return ApiResponse.success(userService.getHotelAdmins(active, pageable));
    }

    @Operation(summary = "Create a hotel admin account",
            description = "Requires SUPER_ADMIN. The role is always ADMIN; arbitrary roles cannot be requested.")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PostMapping("/hotel-admins")
    public ResponseEntity<ApiResponse<UserResponse>> createHotelAdmin(@Valid @RequestBody CreateHotelAdminRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Hotel admin account created", userService.createHotelAdmin(request)));
    }

    @Operation(summary = "Get a hotel admin account and its status", description = "Requires SUPER_ADMIN.")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @GetMapping("/hotel-admins/{userId}")
    public ApiResponse<UserResponse> getHotelAdminById(@PathVariable Long userId) {
        return ApiResponse.success(userService.getHotelAdminById(userId));
    }

    @Operation(summary = "Update hotel admin information", description = "Requires SUPER_ADMIN.")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PatchMapping("/hotel-admins/{userId}")
    public ApiResponse<UserResponse> updateHotelAdmin(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateHotelAdminRequest request
    ) {
        return ApiResponse.success("Hotel admin account updated", userService.updateHotelAdmin(userId, request));
    }

    @Operation(summary = "Activate or deactivate a hotel admin account", description = "Requires SUPER_ADMIN.")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @PatchMapping("/hotel-admins/{userId}/active")
    public ApiResponse<UserResponse> updateHotelAdminActive(
            @PathVariable Long userId,
            @Valid @RequestBody UpdateStaffActiveRequest request
    ) {
        return ApiResponse.success("Hotel admin account updated", userService.updateHotelAdminActive(userId, request));
    }
}
