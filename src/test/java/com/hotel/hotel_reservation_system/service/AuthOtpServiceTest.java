package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.auth.RequestOtpRequest;
import com.hotel.hotel_reservation_system.dto.request.auth.VerifyOtpRequest;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ServiceUnavailableException;
import com.hotel.hotel_reservation_system.mapper.AuthMapper;
import com.hotel.hotel_reservation_system.model.EmailOtpCode;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.EmailOtpCodeRepository;
import com.hotel.hotel_reservation_system.repository.EmailVerificationTokenRepository;
import com.hotel.hotel_reservation_system.repository.PasswordResetTokenRepository;
import com.hotel.hotel_reservation_system.repository.RefreshTokenRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.JwtService;
import com.hotel.hotel_reservation_system.service.impl.AuthServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthOtpServiceTest {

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
    void requestOtpStoresHashedSixDigitCodeAndEmailsIt() {
        User user = unverifiedUser();
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));
        when(emailOtpCodeRepository.save(any(EmailOtpCode.class))).thenAnswer(inv -> inv.getArgument(0));

        RequestOtpRequest request = new RequestOtpRequest();
        request.setEmail(" User@Example.com ");
        authService.requestOtp(request);

        ArgumentCaptor<EmailOtpCode> otpCaptor = ArgumentCaptor.forClass(EmailOtpCode.class);
        verify(emailOtpCodeRepository).save(otpCaptor.capture());
        EmailOtpCode stored = otpCaptor.getValue();
        assertEquals(user, stored.getUser());
        assertFalse(stored.isUsed());
        assertEquals(0, stored.getAttempts());
        assertEquals(5, stored.getMaxAttempts());
        assertNotNull(stored.getExpiresAt());
        assertTrue(stored.getExpiresAt().isAfter(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(9)));

        ArgumentCaptor<String> codeCaptor = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendOtpVerificationEmail(eq("user@example.com"), anyString(), codeCaptor.capture(), eq(10));
        String code = codeCaptor.getValue();
        assertTrue(code.matches("\\d{6}"), "OTP must be 6 digits: " + code);
        assertEquals(sha256Hex(code), stored.getCodeHash(), "DB must store the hash, never the raw code");
        verify(emailOtpCodeRepository).markAllActiveUsedByUser(eq(user), any());
    }

    @Test
    void requestOtpIsSilentForUnknownVerifiedOrInactiveUsers() {
        when(userRepository.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());

        User verified = unverifiedUser();
        verified.setEmailVerified(true);
        when(userRepository.findByEmailIgnoreCase("verified@example.com")).thenReturn(Optional.of(verified));

        User inactive = unverifiedUser();
        inactive.setActive(false);
        when(userRepository.findByEmailIgnoreCase("inactive@example.com")).thenReturn(Optional.of(inactive));

        assertDoesNotThrowSilently("missing@example.com");
        assertDoesNotThrowSilently("verified@example.com");
        assertDoesNotThrowSilently("inactive@example.com");

        verify(emailOtpCodeRepository, never()).save(any());
        verify(emailService, never()).sendOtpVerificationEmail(anyString(), anyString(), anyString(), anyInt());
    }

    @Test
    void requestOtpDoesNotFailWhenEmailSendFails() {
        User user = unverifiedUser();
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));
        when(emailOtpCodeRepository.save(any(EmailOtpCode.class))).thenAnswer(inv -> inv.getArgument(0));
        doThrow(new RuntimeException("mailgun down"))
                .when(emailService).sendOtpVerificationEmail(anyString(), anyString(), anyString(), anyInt());

        RequestOtpRequest request = new RequestOtpRequest();
        request.setEmail("user@example.com");
        assertDoesNotThrow(() -> authService.requestOtp(request));
        verify(emailOtpCodeRepository).save(any(EmailOtpCode.class));
    }

    @Test
    void verifyOtpSuccessMarksUserVerifiedAndSendsWelcomeEmail() {
        User user = unverifiedUser();
        EmailOtpCode otp = activeOtp(user, "123456");
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));
        when(emailOtpCodeRepository.findFirstByUserAndUsedFalseOrderByCreatedAtDesc(user))
                .thenReturn(Optional.of(otp));
        when(emailOtpCodeRepository.save(any(EmailOtpCode.class))).thenAnswer(inv -> inv.getArgument(0));

        VerifyOtpRequest request = new VerifyOtpRequest();
        request.setEmail("user@example.com");
        request.setCode("123456");
        authService.verifyOtp(request);

        assertTrue(user.isEmailVerified());
        assertTrue(otp.isUsed());
        assertNotNull(otp.getUsedAt());
        verify(userRepository).save(user);
        verify(emailService).sendWelcomeEmail("user@example.com", user.getFullName());
    }

    @Test
    void verifyOtpRejectsWrongCodeAndCountsAttempt() {
        User user = unverifiedUser();
        EmailOtpCode otp = activeOtp(user, "123456");
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));
        when(emailOtpCodeRepository.findFirstByUserAndUsedFalseOrderByCreatedAtDesc(user))
                .thenReturn(Optional.of(otp));
        when(emailOtpCodeRepository.save(any(EmailOtpCode.class))).thenAnswer(inv -> inv.getArgument(0));

        VerifyOtpRequest request = new VerifyOtpRequest();
        request.setEmail("user@example.com");
        request.setCode("654321");
        assertThrows(BadRequestException.class, () -> authService.verifyOtp(request));

        assertFalse(user.isEmailVerified());
        assertFalse(otp.isUsed());
        assertEquals(1, otp.getAttempts());
        verify(emailService, never()).sendWelcomeEmail(anyString(), anyString());
    }

    @Test
    void verifyOtpLocksCodeAfterMaxAttempts() {
        User user = unverifiedUser();
        EmailOtpCode otp = activeOtp(user, "123456");
        otp.setAttempts(4);
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));
        when(emailOtpCodeRepository.findFirstByUserAndUsedFalseOrderByCreatedAtDesc(user))
                .thenReturn(Optional.of(otp));
        when(emailOtpCodeRepository.save(any(EmailOtpCode.class))).thenAnswer(inv -> inv.getArgument(0));

        VerifyOtpRequest request = new VerifyOtpRequest();
        request.setEmail("user@example.com");
        request.setCode("654321");
        assertThrows(BadRequestException.class, () -> authService.verifyOtp(request));

        assertTrue(otp.isUsed(), "OTP must be consumed once max attempts are reached");
        assertEquals(5, otp.getAttempts());
    }

    @Test
    void verifyOtpRejectsExpiredCode() {
        User user = unverifiedUser();
        EmailOtpCode otp = activeOtp(user, "123456");
        otp.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).minusSeconds(1));
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));
        when(emailOtpCodeRepository.findFirstByUserAndUsedFalseOrderByCreatedAtDesc(user))
                .thenReturn(Optional.of(otp));
        when(emailOtpCodeRepository.save(any(EmailOtpCode.class))).thenAnswer(inv -> inv.getArgument(0));

        VerifyOtpRequest request = new VerifyOtpRequest();
        request.setEmail("user@example.com");
        request.setCode("123456");
        assertThrows(BadRequestException.class, () -> authService.verifyOtp(request));
        assertTrue(otp.isUsed());
        assertFalse(user.isEmailVerified());
    }

    @Test
    void verifyOtpPreventsReuseAfterSuccess() {
        User user = unverifiedUser();
        when(userRepository.findByEmailIgnoreCase("user@example.com")).thenReturn(Optional.of(user));
        when(emailOtpCodeRepository.findFirstByUserAndUsedFalseOrderByCreatedAtDesc(user))
                .thenReturn(Optional.empty());

        VerifyOtpRequest request = new VerifyOtpRequest();
        request.setEmail("user@example.com");
        request.setCode("123456");
        assertThrows(BadRequestException.class, () -> authService.verifyOtp(request));
        assertFalse(user.isEmailVerified());
    }

    @Test
    void verifyOtpRejectsUnknownAccount() {
        when(userRepository.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());

        VerifyOtpRequest request = new VerifyOtpRequest();
        request.setEmail("missing@example.com");
        request.setCode("123456");
        assertThrows(BadRequestException.class, () -> authService.verifyOtp(request));
    }

    private void assertDoesNotThrowSilently(String email) {
        RequestOtpRequest request = new RequestOtpRequest();
        request.setEmail(email);
        org.junit.jupiter.api.Assertions.assertDoesNotThrow(() -> authService.requestOtp(request));
    }

    private User unverifiedUser() {
        User user = new User();
        user.setId(1L);
        user.setFullName("Test User");
        user.setEmail("user@example.com");
        user.setRole(com.hotel.hotel_reservation_system.enums.UserRole.CUSTOMER);
        user.setActive(true);
        user.setEmailVerified(false);
        return user;
    }

    private EmailOtpCode activeOtp(User user, String rawCode) {
        EmailOtpCode otp = new EmailOtpCode();
        otp.setUser(user);
        otp.setCodeHash(sha256Hex(rawCode));
        otp.setExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(10));
        otp.setAttempts(0);
        otp.setMaxAttempts(5);
        otp.setUsed(false);
        return otp;
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
