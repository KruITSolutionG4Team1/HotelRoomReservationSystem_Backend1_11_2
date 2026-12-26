package com.hotel.hotel_reservation_system.service.impl;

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
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.UnauthorizedException;
import com.hotel.hotel_reservation_system.mapper.AuthMapper;
import com.hotel.hotel_reservation_system.model.EmailOtpCode;
import com.hotel.hotel_reservation_system.model.EmailVerificationToken;
import com.hotel.hotel_reservation_system.model.PasswordResetToken;
import com.hotel.hotel_reservation_system.model.RefreshToken;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.EmailOtpCodeRepository;
import com.hotel.hotel_reservation_system.repository.EmailVerificationTokenRepository;
import com.hotel.hotel_reservation_system.repository.PasswordResetTokenRepository;
import com.hotel.hotel_reservation_system.repository.RefreshTokenRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.security.JwtService;
import com.hotel.hotel_reservation_system.service.AuthService;
import com.hotel.hotel_reservation_system.service.EmailService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.LockedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private static final Logger log = LoggerFactory.getLogger(AuthServiceImpl.class);
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();
    private static final int OTP_CODE_LENGTH = 6;

    private final UserRepository userRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final EmailVerificationTokenRepository emailVerificationTokenRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final EmailOtpCodeRepository emailOtpCodeRepository;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtService jwtService;
    private final AuthMapper authMapper;
    private final EmailService emailService;

    @Value("${app.jwt.access-token-expiration-ms}")
    private long accessTokenExpirationMs;
    @Value("${app.jwt.refresh-token-expiration-ms}")
    private long refreshTokenExpirationMs;
    @Value("${app.auth.email-verification-expiration-ms:86400000}")
    private long emailVerificationExpirationMs;
    @Value("${app.auth.password-reset-expiration-ms:900000}")
    private long passwordResetExpirationMs;
    @Value("${app.auth.otp.expiration-ms:600000}")
    private long otpExpirationMs;
    @Value("${app.auth.otp.max-attempts:5}")
    private int otpMaxAttempts;
    @Value("${app.frontend.base-url:http://localhost:3000}")
    private String frontendBaseUrl;

    @Override
    @Transactional
    public RegisterResponse register(RegisterRequest request) {
        String email = normalizeEmail(request.getEmail());
        String phone = normalizePhone(request.getPhone());
        validatePhone(phone);

        Optional<User> existingOpt = userRepository.findByEmailIgnoreCase(email);
        if (existingOpt.isPresent()) {
            User existing = existingOpt.get();
            if (existing.isEmailVerified() || existing.getRole() != UserRole.CUSTOMER) {
                throw new ConflictException("Email is already registered");
            }
            existing.setFullName(request.getFullName().trim());
            existing.setPhone(phone);
            existing.setPasswordHash(passwordEncoder.encode(request.getPassword()));
            existing.setActive(true);
            existing.setEmailVerified(false);
            User saved = userRepository.save(existing);
            emailVerificationTokenRepository.deleteByUser(saved);
            issueEmailVerificationSafely(saved);
            return authMapper.toRegisterResponse(saved, "Registration successful. Please verify your email.");
        }

        User user = new User();
        user.setFullName(request.getFullName().trim());
        user.setEmail(email);
        user.setPhone(phone);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRole(UserRole.CUSTOMER);
        user.setActive(true);
        user.setEmailVerified(false);

        User saved = userRepository.save(user);
        issueEmailVerificationSafely(saved);
        return authMapper.toRegisterResponse(saved, "Registration successful. Please verify your email.");
    }

    @Override
    @Transactional
    public LoginResponse login(LoginRequest request) {
        String email = normalizeEmail(request.getEmail());
        try {
            authenticationManager.authenticate(
                    new UsernamePasswordAuthenticationToken(email, request.getPassword()));
        } catch (BadCredentialsException ex) {
            throw new UnauthorizedException("Invalid email or password");
        } catch (LockedException | DisabledException ex) {
            throw new UnauthorizedException("Account is inactive");
        }

        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new UnauthorizedException("Invalid email or password"));
        if (!user.isActive()) {
            throw new UnauthorizedException("Account is inactive");
        }
        if (!user.isEmailVerified()) {
            throw new UnauthorizedException("Email is not verified");
        }

        CustomUserDetails principal = new CustomUserDetails(user);
        String accessToken = jwtService.generateAccessToken(principal, Map.of(
                "uid", user.getId(),
                "role", user.getRole().name(),
                "staffDuty", user.getStaffDuty() == null ? "" : user.getStaffDuty().name()
        ));
        String refreshToken = issueRefreshToken(user);

        return LoginResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresIn(accessTokenExpirationMs / 1000)
                .expiresInMs(accessTokenExpirationMs)
                .user(authMapper.toAuthUserResponse(user))
                .build();
    }

    @Override
    @Transactional
    public TokenResponse refresh(RefreshTokenRequest request) {
        String tokenHash = hashToken(requireToken(request == null ? null : request.getRefreshToken(), "Refresh token is required"));
        RefreshToken existing = refreshTokenRepository.findByTokenHashAndRevokedFalse(tokenHash)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh token"));
        if (existing.getExpiresAt().isBefore(nowUtc())) {
            revokeRefreshToken(existing);
            throw new UnauthorizedException("Refresh token expired");
        }

        User user = existing.getUser();
        if (!user.isActive()) {
            throw new UnauthorizedException("Account is inactive");
        }
        if (!user.isEmailVerified()) {
            throw new UnauthorizedException("Email is not verified");
        }

        revokeRefreshToken(existing);

        CustomUserDetails principal = new CustomUserDetails(user);
        String accessToken = jwtService.generateAccessToken(principal, Map.of(
                "uid", user.getId(),
                "role", user.getRole().name(),
                "staffDuty", user.getStaffDuty() == null ? "" : user.getStaffDuty().name()
        ));
        String refreshToken = issueRefreshToken(user);

        return TokenResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresIn(accessTokenExpirationMs / 1000)
                .expiresInMs(accessTokenExpirationMs)
                .build();
    }

    @Override
    @Transactional
    public void logout(RefreshTokenRequest request) {
        if (request == null || request.getRefreshToken() == null || request.getRefreshToken().isBlank()) {
            return;
        }
        String tokenHash = hashToken(request.getRefreshToken());
        refreshTokenRepository.findByTokenHashAndRevokedFalse(tokenHash).ifPresent(this::revokeRefreshToken);
    }

    @Override
    public AuthUserResponse getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !(authentication.getPrincipal() instanceof CustomUserDetails principal)) {
            throw new UnauthorizedException("Unauthorized");
        }
        User user = userRepository.findByEmailIgnoreCase(principal.getUsername())
                .orElseThrow(() -> new UnauthorizedException("Unauthorized"));
        return authMapper.toAuthUserResponse(user);
    }

    @Override
    @Transactional
    public void verifyEmail(VerifyEmailRequest request) {
        String tokenHash = hashToken(requireToken(request == null ? null : request.getToken(), "Verification token is required"));
        EmailVerificationToken token = emailVerificationTokenRepository.findByTokenHashAndUsedFalse(tokenHash)
                .orElseThrow(() -> new BadRequestException("Invalid or expired verification token"));
        if (token.getExpiresAt().isBefore(nowUtc())) {
            token.setUsed(true);
            token.setUsedAt(nowUtc());
            emailVerificationTokenRepository.save(token);
            throw new BadRequestException("Invalid or expired verification token");
        }

        User user = token.getUser();
        token.setUsed(true);
        token.setUsedAt(nowUtc());
        emailVerificationTokenRepository.markAllActiveUsedByUser(user, nowUtc());

        boolean newlyVerified = false;
        if (!user.isEmailVerified()) {
            user.setEmailVerified(true);
            userRepository.save(user);
            newlyVerified = true;
        }
        if (newlyVerified) {
            sendWelcomeEmailSafely(user);
        }
    }

    @Override
    @Transactional
    public void requestOtp(RequestOtpRequest request) {
        String email = normalizeEmail(request == null ? null : request.getEmail());
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user == null || user.isEmailVerified() || !user.isActive()) {
            return;
        }
        emailOtpCodeRepository.markAllActiveUsedByUser(user, nowUtc());
        issueEmailOtpSafely(user);
    }

    @Override
    @Transactional(noRollbackFor = BadRequestException.class)
    public void verifyOtp(VerifyOtpRequest request) {
        String email = normalizeEmail(request == null ? null : request.getEmail());
        String code = request == null || request.getCode() == null ? "" : request.getCode().trim();

        User user = userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new BadRequestException("Invalid or expired OTP"));
        if (user.isEmailVerified() || !user.isActive()) {
            throw new BadRequestException("Invalid or expired OTP");
        }

        EmailOtpCode otp = emailOtpCodeRepository.findFirstByUserAndUsedFalseOrderByCreatedAtDesc(user)
                .orElseThrow(() -> new BadRequestException("Invalid or expired OTP"));
        if (otp.getExpiresAt().isBefore(nowUtc())) {
            markOtpUsed(otp);
            throw new BadRequestException("Invalid or expired OTP");
        }
        if (otp.getAttempts() >= otp.getMaxAttempts()) {
            markOtpUsed(otp);
            throw new BadRequestException("Invalid or expired OTP");
        }

        boolean matches = MessageDigest.isEqual(
                otp.getCodeHash().getBytes(StandardCharsets.UTF_8),
                hashToken(code).getBytes(StandardCharsets.UTF_8));
        if (!matches) {
            otp.setAttempts(otp.getAttempts() + 1);
            if (otp.getAttempts() >= otp.getMaxAttempts()) {
                otp.setUsed(true);
                otp.setUsedAt(nowUtc());
            }
            emailOtpCodeRepository.save(otp);
            throw new BadRequestException("Invalid or expired OTP");
        }

        markOtpUsed(otp);
        emailOtpCodeRepository.markAllActiveUsedByUser(user, nowUtc());

        boolean newlyVerified = false;
        if (!user.isEmailVerified()) {
            user.setEmailVerified(true);
            userRepository.save(user);
            newlyVerified = true;
        }
        if (newlyVerified) {
            sendWelcomeEmailSafely(user);
        }
    }

    @Override
    @Transactional
    public void resendVerification(ResendVerificationRequest request) {
        String email = normalizeEmail(request == null ? null : request.getEmail());
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user == null || user.isEmailVerified() || !user.isActive()) {
            return;
        }
        emailVerificationTokenRepository.markAllActiveUsedByUser(user, nowUtc());
        issueEmailVerificationSafely(user);
    }

    @Override
    @Transactional
    public void forgotPassword(ForgotPasswordRequest request) {
        String email = normalizeEmail(request == null ? null : request.getEmail());
        User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
        if (user == null || !user.isActive() || !user.isEmailVerified()) {
            return;
        }
        passwordResetTokenRepository.markAllActiveUsedByUser(user, nowUtc());
        issuePasswordResetSafely(user);
    }

    @Override
    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        String tokenHash = hashToken(requireToken(request == null ? null : request.getToken(), "Reset token is required"));
        PasswordResetToken token = passwordResetTokenRepository.findByTokenHashAndUsedFalse(tokenHash)
                .orElseThrow(() -> new BadRequestException("Invalid or expired reset token"));
        if (token.getExpiresAt().isBefore(nowUtc())) {
            token.setUsed(true);
            token.setUsedAt(nowUtc());
            passwordResetTokenRepository.save(token);
            throw new BadRequestException("Invalid or expired reset token");
        }

        User user = token.getUser();
        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        userRepository.save(user);

        token.setUsed(true);
        token.setUsedAt(nowUtc());
        passwordResetTokenRepository.save(token);
        passwordResetTokenRepository.markAllActiveUsedByUser(user, nowUtc());
        refreshTokenRepository.revokeAllActiveByUser(user, nowUtc());

        try {
            emailService.sendPasswordResetConfirmationEmail(user.getEmail(), user.getFullName());
        } catch (RuntimeException ex) {
            log.warn("Failed to send password reset confirmation email for user {}", user.getId());
        }
    }

    private void issueEmailVerificationSafely(User user) {
        try {
            issueEmailVerification(user);
        } catch (RuntimeException ex) {
            log.warn("Failed to issue verification email for user {}", user.getId(), ex);
        }
    }

    private void issueEmailOtpSafely(User user) {
        try {
            issueEmailOtp(user);
        } catch (RuntimeException ex) {
            log.warn("Failed to issue verification OTP for user {}", user.getId(), ex);
        }
    }

    private void issuePasswordResetSafely(User user) {
        try {
            issuePasswordReset(user);
        } catch (RuntimeException ex) {
            log.warn("Failed to issue password reset email for user {}", user.getId(), ex);
        }
    }

    private void issueEmailVerification(User user) {
        String rawToken = generateRawToken();
        EmailVerificationToken token = new EmailVerificationToken();
        token.setUser(user);
        token.setTokenHash(hashToken(rawToken));
        token.setExpiresAt(nowUtc().plusSeconds(emailVerificationExpirationMs / 1000));
        token.setUsed(false);
        emailVerificationTokenRepository.save(token);

        String link = frontendBaseUrl + "/auth/email-verification?token=" + rawToken;
        emailService.sendVerificationEmail(user.getEmail(), user.getFullName(), link);
    }

    private void issueEmailOtp(User user) {
        String code = generateOtpCode();
        EmailOtpCode otp = new EmailOtpCode();
        otp.setUser(user);
        otp.setCodeHash(hashToken(code));
        otp.setExpiresAt(nowUtc().plusSeconds(otpExpirationMs / 1000));
        otp.setAttempts(0);
        otp.setMaxAttempts(otpMaxAttempts);
        otp.setUsed(false);
        emailOtpCodeRepository.save(otp);

        int expirationMinutes = (int) Math.max(1, otpExpirationMs / 60_000);
        emailService.sendOtpVerificationEmail(user.getEmail(), user.getFullName(), code, expirationMinutes);
    }

    private void issuePasswordReset(User user) {
        String rawToken = generateRawToken();
        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setTokenHash(hashToken(rawToken));
        token.setExpiresAt(nowUtc().plusSeconds(passwordResetExpirationMs / 1000));
        token.setUsed(false);
        passwordResetTokenRepository.save(token);

        String link = frontendBaseUrl + "/auth/reset-password?token=" + rawToken;
        emailService.sendPasswordResetEmail(user.getEmail(), user.getFullName(), link);
    }

    private void sendWelcomeEmailSafely(User user) {
        try {
            emailService.sendWelcomeEmail(user.getEmail(), user.getFullName());
        } catch (RuntimeException ex) {
            log.warn("Failed to send welcome email for user {}", user.getId());
        }
    }

    private void markOtpUsed(EmailOtpCode otp) {
        otp.setUsed(true);
        otp.setUsedAt(nowUtc());
        emailOtpCodeRepository.save(otp);
    }

    private String generateOtpCode() {
        int value = SECURE_RANDOM.nextInt((int) Math.pow(10, OTP_CODE_LENGTH));
        return String.format("%0" + OTP_CODE_LENGTH + "d", value);
    }

    private String issueRefreshToken(User user) {
        String rawToken = generateRawToken();
        RefreshToken token = new RefreshToken();
        token.setUser(user);
        token.setTokenHash(hashToken(rawToken));
        token.setExpiresAt(nowUtc().plusSeconds(refreshTokenExpirationMs / 1000));
        token.setRevoked(false);
        refreshTokenRepository.save(token);
        return rawToken;
    }

    private void revokeRefreshToken(RefreshToken token) {
        if (!token.isRevoked()) {
            token.setRevoked(true);
            token.setRevokedAt(nowUtc());
            refreshTokenRepository.save(token);
        }
    }

    private String generateRawToken() {
        return UUID.randomUUID() + "-" + UUID.randomUUID();
    }

    private String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    private String normalizeEmail(String email) {
        if (email == null) throw new BadRequestException("Email is required");
        return email.trim().toLowerCase();
    }

    private String normalizePhone(String phone) {
        return com.hotel.hotel_reservation_system.util.PhoneUtil.normalizeToE164(phone);
    }

    private void validatePhone(String phone) {
        // normalization validates via libphonenumber
    }

    private String requireToken(String token, String message) {
        if (token == null || token.isBlank()) {
            throw new BadRequestException(message);
        }
        return token;
    }

    private LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }
}
