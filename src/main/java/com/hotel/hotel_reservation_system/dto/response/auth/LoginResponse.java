package com.hotel.hotel_reservation_system.dto.response.auth;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LoginResponse {
    private String accessToken;
    private String refreshToken;
    private String tokenType; // "Bearer"
    private long expiresIn;
    private long expiresInMs;
    private AuthUserResponse user;
}
