package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.request.user.CreateStaffRequest;
import com.hotel.hotel_reservation_system.dto.request.user.DeactivateAccountRequest;
import com.hotel.hotel_reservation_system.dto.request.user.UpdateProfileRequest;
import com.hotel.hotel_reservation_system.dto.response.user.MyProfileResponse;
import com.hotel.hotel_reservation_system.dto.response.user.UserResponse;
import com.hotel.hotel_reservation_system.enums.RefundStatus;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.exception.UnauthorizedException;
import com.hotel.hotel_reservation_system.mapper.UserMapper;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.RefreshTokenRepository;
import com.hotel.hotel_reservation_system.repository.RefundRepository;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CurrentUserProvider;
import com.hotel.hotel_reservation_system.service.AuditService;
import com.hotel.hotel_reservation_system.service.FileStorageService;
import com.hotel.hotel_reservation_system.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class UserServiceImpl implements UserService {
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final CurrentUserProvider currentUserProvider;
    private final FileStorageService fileStorageService;
    private final ReservationRepository reservationRepository;
    private final RefundRepository refundRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final AuditService auditService;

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

    @Override
    public MyProfileResponse getMyProfile() {
        return userMapper.toMyProfileResponse(getCurrentUser());
    }

    @Override
    @Transactional
    public MyProfileResponse updateMyProfile(UpdateProfileRequest request) {
        User user = getCurrentUser();
        String phone = normalizePhone(request.getPhone());
        String oldImage = user.getProfileImage();
        userMapper.applyProfileUpdate(request, user, phone);
        MyProfileResponse response = userMapper.toMyProfileResponse(userRepository.save(user));
        if (oldImage != null && !oldImage.equals(user.getProfileImage())) {
            fileStorageService.deleteByUrl(oldImage);
        }
        return response;
    }

    @Override
    @Transactional
    public MyProfileResponse uploadProfileImage(MultipartFile file) {
        User user = getCurrentUser();
        String oldImage = user.getProfileImage();
        String imageUrl = fileStorageService.uploadImage(file, "profiles/" + user.getId());
        user.setProfileImage(imageUrl);
        MyProfileResponse response = userMapper.toMyProfileResponse(userRepository.save(user));
        fileStorageService.deleteByUrl(oldImage);
        return response;
    }

    @Override
    @Transactional
    public MyProfileResponse deleteProfileImage() {
        User user = getCurrentUser();
        String oldImage = user.getProfileImage();
        user.setProfileImage(null);
        MyProfileResponse response = userMapper.toMyProfileResponse(userRepository.save(user));
        fileStorageService.deleteByUrl(oldImage);
        return response;
    }

    @Override
    @Transactional
    public void deactivateMyAccount(DeactivateAccountRequest request) {
        User user = getCurrentUser();
        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new UnauthorizedException("Invalid password");
        }
        if (!user.isActive()) {
            return;
        }

        List<ReservationStatus> blockingStatuses = List.of(ReservationStatus.PENDING, ReservationStatus.CONFIRMED, ReservationStatus.CHECKED_IN);
        boolean hasBlockingReservation = reservationRepository.findByCustomerIdOrderByCreatedAtDesc(user.getId()).stream()
                .anyMatch(r -> blockingStatuses.contains(r.getStatus()));
        if (hasBlockingReservation) {
            throw new ConflictException("Account cannot be deactivated while you have active or upcoming reservations");
        }

        boolean hasPendingRefund = refundRepository.findByReservationCustomerIdOrderByCreatedAtDesc(user.getId(), org.springframework.data.domain.Pageable.unpaged())
                .getContent().stream().anyMatch(r -> r.getRefundStatus() == RefundStatus.PENDING || r.getRefundStatus() == RefundStatus.APPROVED);
        if (hasPendingRefund) {
            throw new ConflictException("Account cannot be deactivated while refunds are pending or approved");
        }

        String oldImage = user.getProfileImage();
        user.setActive(false);
        user.setProfileImage(null);
        userRepository.save(user);
        refreshTokenRepository.revokeAllActiveByUser(user, LocalDateTime.now(ZoneOffset.UTC));
        fileStorageService.deleteByUrl(oldImage);
        auditService.record(user, "ACCOUNT_DEACTIVATED", "User", user.getId(), java.util.Map.of("active", true), java.util.Map.of("active", false), "Customer self-deactivated account");
    }

    private User getCurrentUser() {
        Long userId = currentUserProvider.requirePrincipal().getId();
        return userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }

    private String normalizePhone(String phone) {
        return com.hotel.hotel_reservation_system.util.PhoneUtil.normalizeToE164(phone);
    }
}
