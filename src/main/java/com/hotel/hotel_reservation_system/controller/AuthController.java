package com.hotel.hotel_reservation_system.controller;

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
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.security.AuthRateLimiter;
import com.hotel.hotel_reservation_system.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;
    private final AuthRateLimiter authRateLimiter;

    @Value("${app.auth.rate-limit.trusted-proxy-count:1}")
    private int trustedProxyCount;

    @PostMapping("/register")
    public ApiResponse<RegisterResponse> register(@Valid @RequestBody RegisterRequest request, HttpServletRequest httpRequest) {
        authRateLimiter.check("register", clientKey(httpRequest, request.getEmail()));
        return ApiResponse.success(authService.register(request));
    }

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        authRateLimiter.check("login", clientKey(httpRequest, request.getEmail()));
        return ApiResponse.success(authService.login(request));
    }

    @PostMapping("/refresh")
    public ApiResponse<TokenResponse> refresh(@Valid @RequestBody RefreshTokenRequest request, HttpServletRequest httpRequest) {
        authRateLimiter.check("refresh", clientKey(httpRequest, null));
        return ApiResponse.success(authService.refresh(request));
    }

    @PostMapping("/logout")
    public ApiResponse<Void> logout(@RequestBody(required = false) RefreshTokenRequest request, HttpServletRequest httpRequest) {
        authRateLimiter.check("logout", clientKey(httpRequest, null));
        authService.logout(request);
        return ApiResponse.success("Logged out", null);
    }

    @PostMapping("/verify-email")
    public ApiResponse<Void> verifyEmail(@Valid @RequestBody VerifyEmailRequest request, HttpServletRequest httpRequest) {
        authRateLimiter.check("verify-email", clientKey(httpRequest, null));
        authService.verifyEmail(request);
        return ApiResponse.success("Email verified", null);
    }

    @PostMapping("/request-otp")
    public ApiResponse<Void> requestOtp(@Valid @RequestBody RequestOtpRequest request, HttpServletRequest httpRequest) {
        authRateLimiter.check("request-otp", clientKey(httpRequest, request.getEmail()));
        authService.requestOtp(request);
        return ApiResponse.success("If the account exists, a verification code has been sent", null);
    }

    @PostMapping("/verify-otp")
    public ApiResponse<Void> verifyOtp(@Valid @RequestBody VerifyOtpRequest request, HttpServletRequest httpRequest) {
        authRateLimiter.check("verify-otp", clientKey(httpRequest, request.getEmail()));
        authService.verifyOtp(request);
        return ApiResponse.success("Email verified", null);
    }

    @PostMapping("/resend-verification")
    public ApiResponse<Void> resendVerification(@Valid @RequestBody ResendVerificationRequest request, HttpServletRequest httpRequest) {
        authRateLimiter.check("resend-verification", clientKey(httpRequest, request.getEmail()));
        authService.resendVerification(request);
        return ApiResponse.success("If the account exists, a verification email has been sent", null);
    }

    @PostMapping("/forgot-password")
    public ApiResponse<Void> forgotPassword(@Valid @RequestBody ForgotPasswordRequest request, HttpServletRequest httpRequest) {
        authRateLimiter.check("forgot-password", clientKey(httpRequest, request.getEmail()));
        authService.forgotPassword(request);
        return ApiResponse.success("If the account exists, a password reset email has been sent", null);
    }

    @PostMapping("/reset-password")
    public ApiResponse<Void> resetPassword(@Valid @RequestBody ResetPasswordRequest request, HttpServletRequest httpRequest) {
        authRateLimiter.check("reset-password", clientKey(httpRequest, null));
        authService.resetPassword(request);
        return ApiResponse.success("Password reset successful", null);
    }

    @GetMapping("/me")
    public ApiResponse<AuthUserResponse> me() {
        return ApiResponse.success(authService.getCurrentUser());
    }

    private String clientKey(HttpServletRequest request, String email) {
        String normalizedEmail = email == null ? "" : email.trim().toLowerCase();
        return resolveClientIp(request) + ":" + normalizedEmail;
    }

    private String resolveClientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Forwarded-For");
        if (forwarded != null && !forwarded.isBlank()) {
            String[] hops = forwarded.split(",");
            int trusted = Math.max(trustedProxyCount, 1);
            int index = Math.max(hops.length - trusted, 0);
            String candidate = hops[index].trim();
            if (!candidate.isBlank()) {
                return candidate;
            }
        }
        return request.getRemoteAddr();
    }
}
