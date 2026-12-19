package com.hotel.hotel_reservation_system.controller;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.hotel.hotel_reservation_system.dto.request.user.DeactivateAccountRequest;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.service.UserService;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;

@RestController
@RequestMapping("/api/v1/me/account")
@RequiredArgsConstructor
@Tag(name = "Customer Account")
@SecurityRequirement(name = "bearerAuth")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerAccountController {

    private final UserService userService;

    @Operation(summary = "Deactivate current customer account")
    @DeleteMapping
    public ApiResponse<Void> deactivateMyAccount(@Valid @RequestBody DeactivateAccountRequest request) {
        userService.deactivateMyAccount(request);
        return ApiResponse.success("Account deactivated", null);
    }
}
