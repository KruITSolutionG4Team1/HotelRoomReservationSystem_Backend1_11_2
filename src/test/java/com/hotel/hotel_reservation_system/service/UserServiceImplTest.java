package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.user.UpdateProfileRequest;
import com.hotel.hotel_reservation_system.dto.response.user.MyProfileResponse;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.mapper.UserMapper;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CurrentUserProvider;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.service.impl.UserServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.never;
import static org.mockito.ArgumentMatchers.any;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.hotel.hotel_reservation_system.dto.request.user.DeactivateAccountRequest;
import com.hotel.hotel_reservation_system.enums.RefundStatus;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.UnauthorizedException;
import com.hotel.hotel_reservation_system.model.Refund;
import com.hotel.hotel_reservation_system.model.Reservation;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.util.List;

@ExtendWith(MockitoExtension.class)
class UserServiceImplTest {

    @Mock
    private UserRepository userRepository;
    @Mock
    private PasswordEncoder passwordEncoder;
    @Mock
    private UserMapper userMapper;
    @Mock
    private CurrentUserProvider currentUserProvider;
    @Mock
    private com.hotel.hotel_reservation_system.service.FileStorageService fileStorageService;
    @Mock
    private com.hotel.hotel_reservation_system.repository.ReservationRepository reservationRepository;
    @Mock
    private com.hotel.hotel_reservation_system.repository.RefundRepository refundRepository;
    @Mock
    private com.hotel.hotel_reservation_system.repository.RefreshTokenRepository refreshTokenRepository;
    @Mock
    private com.hotel.hotel_reservation_system.service.AuditService auditService;

    @InjectMocks
    private UserServiceImpl userService;

    @Test
    void updateMyProfileUsesCurrentUserAndNormalizedPhoneOnly() {
        User user = customer();
        UpdateProfileRequest request = updateRequest();
        MyProfileResponse expected = MyProfileResponse.builder().id(user.getId()).fullName("New Name").build();

        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(user));
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);
        when(userMapper.toMyProfileResponse(user)).thenReturn(expected);

        assertSame(expected, userService.updateMyProfile(request));

        verify(userMapper).applyProfileUpdate(request, user, "+85512345678");
        verify(userRepository).save(user);
    }

    @Test
    void getMyProfileReturnsAuthenticatedUserProfile() {
        User user = customer();
        MyProfileResponse expected = MyProfileResponse.builder().id(user.getId()).build();

        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(user));
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(userMapper.toMyProfileResponse(user)).thenReturn(expected);

        assertSame(expected, userService.getMyProfile());
        assertEquals(user.getId(), expected.getId());
    }

    private UpdateProfileRequest updateRequest() {
        UpdateProfileRequest request = new UpdateProfileRequest();
        request.setFullName("New Name");
        request.setPhone("+85512345678");
        request.setProfileImage("https://example.com/avatar.png");
        return request;
    }

    @Test
    void deactivateMyAccountDeactivatesAndRevokesTokens() {
        User user = customer();
        user.setPasswordHash("hashed");
        user.setProfileImage("https://pub.example.com/profiles/7/old.png");
        DeactivateAccountRequest req = new DeactivateAccountRequest();
        req.setPassword("pw");

        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(user));
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("pw", "hashed")).thenReturn(true);
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(reservationRepository.findByCustomerIdOrderByCreatedAtDesc(user.getId())).thenReturn(List.of());
        when(refundRepository.findByReservationCustomerIdOrderByCreatedAtDesc(any(), any())).thenReturn(new PageImpl<>(List.of()));

        userService.deactivateMyAccount(req);

        assertEquals(false, user.isActive());
        assertEquals(null, user.getProfileImage());
        verify(refreshTokenRepository).revokeAllActiveByUser(any(User.class), any());
        verify(fileStorageService).deleteByUrl("https://pub.example.com/profiles/7/old.png");
        verify(userRepository).save(user);
        verify(auditService).record(any(User.class), any(String.class), any(String.class), any(Long.class), any(), any(), any());
    }

    @Test
    void deactivateMyAccountRejectsWrongPassword() {
        User user = customer();
        user.setPasswordHash("hashed");
        DeactivateAccountRequest req = new DeactivateAccountRequest();
        req.setPassword("bad");
        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(user));
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("bad", "hashed")).thenReturn(false);

        assertThrows(UnauthorizedException.class, () -> userService.deactivateMyAccount(req));
        verify(userRepository, never()).save(any());
    }

    @Test
    void deactivateMyAccountBlocksActiveReservation() {
        User user = customer();
        user.setPasswordHash("hashed");
        DeactivateAccountRequest req = new DeactivateAccountRequest();
        req.setPassword("pw");
        Reservation r = new Reservation();
        r.setStatus(ReservationStatus.CONFIRMED);
        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(user));
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("pw", "hashed")).thenReturn(true);
        when(reservationRepository.findByCustomerIdOrderByCreatedAtDesc(user.getId())).thenReturn(List.of(r));

        assertThrows(ConflictException.class, () -> userService.deactivateMyAccount(req));
        verify(userRepository, never()).save(any());
    }

    @Test
    void deleteProfileImageClearsAndDeletesR2Object() {
        User user = customer();
        user.setProfileImage("https://pub.example.com/profiles/7/old.png");
        MyProfileResponse expected = MyProfileResponse.builder().id(user.getId()).profileImage(null).build();
        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(user));
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(userRepository.save(user)).thenReturn(user);
        when(userMapper.toMyProfileResponse(user)).thenReturn(expected);

        MyProfileResponse actual = userService.deleteProfileImage();

        assertSame(expected, actual);
        assertEquals(null, user.getProfileImage());
        verify(fileStorageService).deleteByUrl("https://pub.example.com/profiles/7/old.png");
    }

    @Test
    void deactivateMyAccountBlocksPendingRefund() {
        User user = customer();
        user.setPasswordHash("hashed");
        DeactivateAccountRequest req = new DeactivateAccountRequest();
        req.setPassword("pw");
        Refund refund = new Refund();
        refund.setRefundStatus(RefundStatus.PENDING);
        when(currentUserProvider.requirePrincipal()).thenReturn(new CustomUserDetails(user));
        when(userRepository.findById(user.getId())).thenReturn(Optional.of(user));
        when(passwordEncoder.matches("pw", "hashed")).thenReturn(true);
        when(reservationRepository.findByCustomerIdOrderByCreatedAtDesc(user.getId())).thenReturn(List.of());
        when(refundRepository.findByReservationCustomerIdOrderByCreatedAtDesc(any(), any())).thenReturn(new PageImpl<>(List.of(refund)));

        assertThrows(ConflictException.class, () -> userService.deactivateMyAccount(req));
        verify(userRepository, never()).save(any());
    }

    private User customer() {
        User user = new User();
        user.setId(7L);
        user.setFullName("Old Name");
        user.setEmail("customer@example.com");
        user.setPhone("+15559999999");
        user.setRole(UserRole.CUSTOMER);
        user.setActive(true);
        return user;
    }
}
