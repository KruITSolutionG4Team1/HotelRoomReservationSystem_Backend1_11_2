package com.hotel.hotel_reservation_system.mapper;

import com.hotel.hotel_reservation_system.dto.request.user.UpdateProfileRequest;
import com.hotel.hotel_reservation_system.dto.response.user.MyProfileResponse;
import com.hotel.hotel_reservation_system.dto.response.user.UserResponse;
import com.hotel.hotel_reservation_system.model.User;
import org.springframework.stereotype.Component;

@Component
public class UserMapper {
    public UserResponse toResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .role(user.getRole())
                .staffDuty(user.getStaffDuty())
                .emailVerified(user.isEmailVerified())
                .active(user.isActive())
                .build();
    }

    public MyProfileResponse toMyProfileResponse(User user) {
        return MyProfileResponse.builder()
                .id(user.getId())
                .fullName(user.getFullName())
                .email(user.getEmail())
                .phone(user.getPhone())
                .profileImage(user.getProfileImage())
                .role(user.getRole())
                .emailVerified(user.isEmailVerified())
                .active(user.isActive())
                .createdAt(user.getCreatedAt())
                .build();
    }

    public void applyProfileUpdate(UpdateProfileRequest request, User user, String normalizedPhone) {
        user.setFullName(request.getFullName().trim());
        user.setPhone(normalizedPhone);
        user.setProfileImage(request.getProfileImage());
    }
}
