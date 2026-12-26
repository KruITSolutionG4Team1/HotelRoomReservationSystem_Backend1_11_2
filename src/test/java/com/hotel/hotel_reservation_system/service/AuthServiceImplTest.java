package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.auth.ForgotPasswordRequest;
import com.hotel.hotel_reservation_system.dto.request.auth.LoginRequest;
import com.hotel.hotel_reservation_system.dto.request.auth.RegisterRequest;
import com.hotel.hotel_reservation_system.dto.request.auth.ResetPasswordRequest;
import com.hotel.hotel_reservation_system.dto.request.auth.VerifyEmailRequest;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.UnauthorizedException;
import com.hotel.hotel_reservation_system.mapper.AuthMapper;
import com.hotel.hotel_reservation_system.model.EmailVerificationToken;
import com.hotel.hotel_reservation_system.model.PasswordResetToken;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.EmailOtpCodeRepository;
import com.hotel.hotel_reservation_system.repository.EmailVerificationTokenRepository;
import com.hotel.hotel_reservation_system.repository.PasswordResetTokenRepository;
import com.hotel.hotel_reservation_system.repository.RefreshTokenRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.security.JwtService;
import com.hotel.hotel_reservation_system.service.impl.AuthServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AuthServiceImplTest {

    @Mock private UserRepository userRepository;
    @Mock private RefreshTokenRepository refreshTokenRepository;
    @Mock private EmailVerificationTokenRepository emailVerificationTokenRepository;
    @Mock private PasswordResetTokenRepository passwordResetTokenRepository;
    @Mock private EmailOtpCodeRepository emailOtpCodeRepository;
    @Mock private PasswordEncoder passwordEncoder;
    @Mock private AuthenticationManager authenticationManager;
    @Mock private JwtService jwtService;
    @Mock private AuthMapper authMapper;
    @Mock private EmailService emailService;

    private AuthServiceImpl authService;

    @BeforeEach
    void setUp() {
        authService = new AuthServiceImpl(userRepository, refreshTokenRepository,
                emailVerificationTokenRepository, passwordResetTokenRepository,
                emailOtpCodeRepository, passwordEncoder, authenticationManager, jwtService, authMapper, emailService);
        ReflectionTestUtils.setField(authService, "accessTokenExpirationMs", 900000L);
        ReflectionTestUtils.setField(authService, "refreshTokenExpirationMs", 604800000L);
        ReflectionTestUtils.setField(authService, "emailVerificationExpirationMs", 86400000L);
        ReflectionTestUtils.setField(authService, "passwordResetExpirationMs", 900000L);
        ReflectionTestUtils.setField(authService, "otpExpirationMs", 600000L);
        ReflectionTestUtils.setField(authService, "otpMaxAttempts", 5);
        ReflectionTestUtils.setField(authService, "frontendBaseUrl", "http://localhost:3000");
    }

    @Test
    void registerHashesPasswordAssignsCustomerAndSendsVerification() {
        RegisterRequest request = new RegisterRequest();
        request.setFullName("Test User");
        request.setEmail(" Test@Example.com ");
        request.setPhone("+855 12 345 678");
        request.setPassword("Password1!");

        when(userRepository.findByEmailIgnoreCase("test@example.com")).thenReturn(Optional.empty());
        when(passwordEncoder.encode("Password1!")).thenReturn("hashed");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });
        when(authMapper.toRegisterResponse(any(User.class), anyString())).thenCallRealMethod();

        var response = authService.register(request);

        ArgumentCaptor<User> userCaptor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(userCaptor.capture());
        User saved = userCaptor.getValue();
        assertEquals("test@example.com", saved.getEmail());
        assertEquals("+85512345678", saved.getPhone());
        assertEquals("hashed", saved.getPasswordHash());
        assertEquals(UserRole.CUSTOMER, saved.getRole());
        assertFalse(saved.isEmailVerified());
        assertTrue(saved.isActive());
        verify(emailVerificationTokenRepository).save(any(EmailVerificationToken.class));
        verify(emailService).sendVerificationEmail(eq("test@example.com"), anyString(), contains("/auth/email-verification?token="));
        assertEquals(UserRole.CUSTOMER, response.getRole());
    }

    @Test
    void registerRejectsDuplicateVerifiedEmail() {
        RegisterRequest request = new RegisterRequest();
        request.setFullName("Test User");
        request.setEmail("test@example.com");
        request.setPhone("012345678");
        request.setPassword("Password1!");

        User existing = new User();
        existing.setEmail("test@example.com");
        existing.setEmailVerified(true);
        existing.setRole(UserRole.CUSTOMER);
        when(userRepository.findByEmailIgnoreCase("test@example.com")).thenReturn(Optional.of(existing));

        assertThrows(ConflictException.class, () -> authService.register(request));
        verify(userRepository, never()).save(any());
    }

    @Test
    void registerRefreshesUnverifiedCustomerInsteadOfConflicting() {
        RegisterRequest request = new RegisterRequest();
        request.setFullName("New Name");
        request.setEmail("test@example.com");
        request.setPhone("+855 12 345 678");
        request.setPassword("NewPassword1!");

        User existing = new User();
        existing.setId(5L);
        existing.setEmail("test@example.com");
        existing.setEmailVerified(false);
        existing.setRole(UserRole.CUSTOMER);
        existing.setActive(true);
        when(userRepository.findByEmailIgnoreCase("test@example.com")).thenReturn(Optional.of(existing));
        when(passwordEncoder.encode("NewPassword1!")).thenReturn("new-hash");
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));
        when(authMapper.toRegisterResponse(any(User.class), anyString())).thenCallRealMethod();

        var response = authService.register(request);

        assertEquals("New Name", existing.getFullName());
        assertEquals("+85512345678", existing.getPhone());
        assertEquals("new-hash", existing.getPasswordHash());
        assertFalse(existing.isEmailVerified());
        verify(emailVerificationTokenRepository).deleteByUser(existing);
        verify(emailVerificationTokenRepository).save(any(EmailVerificationToken.class));
        verify(emailService).sendVerificationEmail(eq("test@example.com"), anyString(), contains("/auth/email-verification?token="));
        assertEquals(UserRole.CUSTOMER, response.getRole());
    }

    @Test
    void registerRejectsInvalidPhone() {
        RegisterRequest request = new RegisterRequest();
        request.setFullName("Test User");
        request.setEmail("test@example.com");
        request.setPhone("123");
        request.setPassword("Password1!");

        assertThrows(BadRequestException.class, () -> authService.register(request));
        verify(userRepository, never()).findByEmailIgnoreCase(anyString());
    }

    @Test
    void loginRejectsInvalidCredentials() {
        LoginRequest request = new LoginRequest();
        request.setEmail("test@example.com");
        request.setPassword("bad");

        when(authenticationManager.authenticate(any())).thenThrow(new BadCredentialsException("bad"));

        assertThrows(UnauthorizedException.class, () -> authService.login(request));
    }

    @Test
    void loginRejectsUnverifiedUser() {
        LoginRequest request = new LoginRequest();
        request.setEmail("test@example.com");
        request.setPassword("Password1!");

        User user = new User();
        user.setId(1L);
        user.setEmail("test@example.com");
        user.setPasswordHash("hashed");
        user.setRole(UserRole.CUSTOMER);
        user.setActive(true);
        user.setEmailVerified(false);

        when(authenticationManager.authenticate(any())).thenReturn(
                new UsernamePasswordAuthenticationToken("test@example.com", "Password1!"));
        when(userRepository.findByEmailIgnoreCase("test@example.com")).thenReturn(Optional.of(user));

        assertThrows(UnauthorizedException.class, () -> authService.login(request));
        verify(refreshTokenRepository, never()).save(any());
    }

    @Test
    void verifyEmailMarksUserVerifiedAndConsumesToken() {
        User user = new User();
        user.setId(1L);
        user.setEmail("test@example.com");
        user.setRole(UserRole.CUSTOMER);
        user.setActive(true);
        user.setEmailVerified(false);

        EmailVerificationToken token = new EmailVerificationToken();
        token.setUser(user);
        token.setTokenHash("hash");
        token.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(10));
        token.setUsed(false);

        when(emailVerificationTokenRepository.findByTokenHashAndUsedFalse(anyString())).thenReturn(Optional.of(token));

        VerifyEmailRequest request = new VerifyEmailRequest();
        request.setToken("raw-token");
        authService.verifyEmail(request);

        assertTrue(user.isEmailVerified());
        assertTrue(token.isUsed());
        verify(userRepository).save(user);
        verify(emailVerificationTokenRepository).markAllActiveUsedByUser(eq(user), any());
    }

    @Test
    void forgotPasswordDoesNotRevealMissingAccount() {
        ForgotPasswordRequest request = new ForgotPasswordRequest();
        request.setEmail("missing@example.com");
        when(userRepository.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());

        assertDoesNotThrow(() -> authService.forgotPassword(request));
        verify(passwordResetTokenRepository, never()).save(any());
        verify(emailService, never()).sendPasswordResetEmail(anyString(), anyString(), anyString());
    }

    @Test
    void resetPasswordUpdatesPasswordAndRevokesRefreshTokens() {
        User user = new User();
        user.setId(1L);
        user.setEmail("test@example.com");
        user.setRole(UserRole.CUSTOMER);
        user.setActive(true);
        user.setEmailVerified(true);

        PasswordResetToken token = new PasswordResetToken();
        token.setUser(user);
        token.setTokenHash("hash");
        token.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(10));
        token.setUsed(false);

        when(passwordResetTokenRepository.findByTokenHashAndUsedFalse(anyString())).thenReturn(Optional.of(token));
        when(passwordEncoder.encode("NewPassword1!")).thenReturn("new-hash");

        ResetPasswordRequest request = new ResetPasswordRequest();
        request.setToken("raw-token");
        request.setNewPassword("NewPassword1!");

        authService.resetPassword(request);

        assertEquals("new-hash", user.getPasswordHash());
        assertTrue(token.isUsed());
        verify(passwordResetTokenRepository).markAllActiveUsedByUser(eq(user), any());
        verify(refreshTokenRepository).revokeAllActiveByUser(eq(user), any());
    }
}
