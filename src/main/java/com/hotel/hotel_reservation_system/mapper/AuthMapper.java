package com.hotel.hotel_reservation_system.mapper;

import org.springframework.stereotype.Component;

import com.hotel.hotel_reservation_system.dto.response.auth.AuthUserResponse;
import com.hotel.hotel_reservation_system.dto.response.auth.RegisterResponse;
import com.hotel.hotel_reservation_system.model.User;

@Component
public class AuthMapper {
    public AuthUserResponse toAuthUserResponse(User user) {
        return AuthUserResponse.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .role(user.getRole())
                .staffDuty(user.getStaffDuty())
                .emailVerified(user.isEmailVerified())
                .build();
    }
    public RegisterResponse toRegisterResponse(User user, String message) {
        return RegisterResponse.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .role(user.getRole())
                .emailVerified(user.isEmailVerified())
                .message(message)
                .build();
    }
}
