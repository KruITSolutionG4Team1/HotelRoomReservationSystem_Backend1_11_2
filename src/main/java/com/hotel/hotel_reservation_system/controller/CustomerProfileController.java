package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.user.UpdateProfileRequest;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.user.MyProfileResponse;
import com.hotel.hotel_reservation_system.service.UserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/me/profile")
@RequiredArgsConstructor
@PreAuthorize("hasRole('CUSTOMER')")
@Tag(name = "Customer Profile", description = "Customer-owned profile endpoints")
public class CustomerProfileController {

    private final UserService userService;

    @Operation(summary = "Get current customer profile")
    @GetMapping
    public ApiResponse<MyProfileResponse> getMyProfile() {
        return ApiResponse.success(userService.getMyProfile());
    }

    @Operation(summary = "Update current customer profile")
    @PutMapping
    public ApiResponse<MyProfileResponse> updateMyProfile(@Valid @RequestBody UpdateProfileRequest request) {
        return ApiResponse.success("Profile updated", userService.updateMyProfile(request));
    }
}
