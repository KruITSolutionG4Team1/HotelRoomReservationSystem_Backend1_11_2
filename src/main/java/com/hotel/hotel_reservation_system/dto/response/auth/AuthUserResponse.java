package com.hotel.hotel_reservation_system.dto.response.auth;

import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;

import lombok.*;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AuthUserResponse {
    private Long id;
    private String fullName;
    private String email;
    private String phone;
    private UserRole role;
    private StaffDuty staffDuty;
    private boolean emailVerified;
}
