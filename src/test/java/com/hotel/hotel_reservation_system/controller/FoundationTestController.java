package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/test/foundation")
public class FoundationTestController {

    @GetMapping("/success")
    public ApiResponse<Map<String, String>> success() {
        return ApiResponse.success(Map.of("status", "ok"));
    }

    @PostMapping("/validate")
    public ApiResponse<Map<String, String>> validate(@Valid @RequestBody TestRequest request) {
        return ApiResponse.success(Map.of("name", request.name()));
    }

    @GetMapping("/not-found")
    public ApiResponse<Void> notFound() {
        throw new ResourceNotFoundException("Missing resource");
    }

    public record TestRequest(@NotBlank(message = "must not be blank") String name) {
    }
}
