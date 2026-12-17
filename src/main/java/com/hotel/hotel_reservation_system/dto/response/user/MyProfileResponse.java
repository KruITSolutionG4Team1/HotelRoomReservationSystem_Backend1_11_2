package com.hotel.hotel_reservation_system.dto.response.user;

import com.hotel.hotel_reservation_system.enums.UserRole;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MyProfileResponse {
    private Long id;
    private String fullName;
    private String email;
    private String phone;
    private String profileImage;
    private UserRole role;
    private boolean emailVerified;
    private boolean active;
    private LocalDateTime createdAt;
}
