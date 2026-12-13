package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.request.user.CreateStaffRequest;
import com.hotel.hotel_reservation_system.dto.response.user.UserResponse;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.mapper.UserMapper;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class UserServiceImpl implements UserService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;

    @Override
    @Transactional
    public UserResponse createStaff(CreateStaffRequest request) {
        if (request.getRole() == UserRole.CUSTOMER) {
            throw new BadRequestException("Use registration endpoint for customer accounts");
        }
        if (request.getRole() == UserRole.STAFF && request.getStaffDuty() == null) {
            throw new BadRequestException("staffDuty is required for STAFF role");
        }
        if (request.getRole() != UserRole.STAFF && request.getStaffDuty() != null) {
            throw new BadRequestException("staffDuty is only allowed for STAFF role");
        }

        String email = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Email is already registered");
        }

        String phone = normalizePhone(request.getPhone());
        validatePhone(phone);

        User user = new User();
        user.setFullName(request.getFullName().trim());
        user.setEmail(email);
        user.setPhone(phone);
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRole(request.getRole());
        user.setStaffDuty(request.getRole() == UserRole.STAFF ? request.getStaffDuty() : null);
        user.setActive(true);
        user.setEmailVerified(true);

        return userMapper.toResponse(userRepository.save(user));
    }

    private String normalizePhone(String phone) {
        return com.hotel.hotel_reservation_system.util.PhoneUtil.normalizeToE164(phone);
    }

    private void validatePhone(String phone) {
        // normalization validates via libphonenumber
    }
}
