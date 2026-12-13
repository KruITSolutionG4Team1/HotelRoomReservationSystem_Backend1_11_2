package com.hotel.hotel_reservation_system.dto.response.auth;

import com.hotel.hotel_reservation_system.enums.UserRole;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter 
@Builder 
@NoArgsConstructor 
@AllArgsConstructor
public class RegisterResponse {
    private Long id;
    private String fullName;
    private String email;
    private UserRole role;
    private boolean emailVerified;
    private String message;
}
