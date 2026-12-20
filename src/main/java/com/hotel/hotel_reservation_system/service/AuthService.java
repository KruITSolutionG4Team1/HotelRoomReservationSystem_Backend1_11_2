package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.auth.ForgotPasswordRequest;
import com.hotel.hotel_reservation_system.dto.request.auth.LoginRequest;
import com.hotel.hotel_reservation_system.dto.request.auth.RefreshTokenRequest;
import com.hotel.hotel_reservation_system.dto.request.auth.RegisterRequest;
import com.hotel.hotel_reservation_system.dto.request.auth.RequestOtpRequest;
import com.hotel.hotel_reservation_system.dto.request.auth.ResendVerificationRequest;
import com.hotel.hotel_reservation_system.dto.request.auth.ResetPasswordRequest;
import com.hotel.hotel_reservation_system.dto.request.auth.VerifyEmailRequest;
import com.hotel.hotel_reservation_system.dto.request.auth.VerifyOtpRequest;
import com.hotel.hotel_reservation_system.dto.response.auth.AuthUserResponse;
import com.hotel.hotel_reservation_system.dto.response.auth.LoginResponse;
import com.hotel.hotel_reservation_system.dto.response.auth.RegisterResponse;
import com.hotel.hotel_reservation_system.dto.response.auth.TokenResponse;

public interface AuthService {
    RegisterResponse register(RegisterRequest request);
    LoginResponse login(LoginRequest request);
    TokenResponse refresh(RefreshTokenRequest request);
    void logout(RefreshTokenRequest request);
    AuthUserResponse getCurrentUser();
    void verifyEmail(VerifyEmailRequest request);
    void requestOtp(RequestOtpRequest request);
    void verifyOtp(VerifyOtpRequest request);
    void resendVerification(ResendVerificationRequest request);
    void forgotPassword(ForgotPasswordRequest request);
    void resetPassword(ResetPasswordRequest request);
}
