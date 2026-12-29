package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.system.UpdateSystemSettingRequest;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.system.SystemSettingResponse;
import com.hotel.hotel_reservation_system.dto.response.system.SystemSettingsResponse;
import com.hotel.hotel_reservation_system.service.SystemSettingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RequestMapping("/api/v1/system-settings")
@RequiredArgsConstructor
@Tag(name = "System Settings", description = "Application-wide configuration status for Super Admin (secrets are never exposed)")
public class SystemSettingController {

    private final SystemSettingService systemSettingService;

    @Operation(summary = "Get system settings and configuration status",
            description = "Returns stored settings plus email and payment configuration status. "
                    + "Secret keys, passwords and SMTP credentials are never included.")
    @GetMapping
    public ApiResponse<SystemSettingsResponse> getAll() {
        return ApiResponse.success(systemSettingService.getAll());
    }

    @Operation(summary = "Update an existing system setting",
            description = "Updates the value of an existing setting key. Sensitive keys "
                    + "(password/secret/token/api-key) are rejected. Creating new keys is not allowed.")
    @PutMapping("/{settingKey}")
    public ApiResponse<SystemSettingResponse> update(
            @PathVariable String settingKey,
            @Valid @RequestBody UpdateSystemSettingRequest request) {
        return ApiResponse.success("System setting updated",
                systemSettingService.update(settingKey, request.getSettingValue()));
    }
}
