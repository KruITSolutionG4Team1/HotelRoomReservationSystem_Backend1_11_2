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

    private User customer() {
        User user = new User();
        user.setId(7L);
        user.setFullName("Old Name");
        user.setEmail("customer@example.com");
        user.setPhone("+15559999999");
        user.setRole(UserRole.CUSTOMER);
        return user;
    }
}
