package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.request.user.CreateHotelAdminRequest;
import com.hotel.hotel_reservation_system.dto.request.user.CreateStaffRequest;
import com.hotel.hotel_reservation_system.dto.request.user.DeactivateAccountRequest;
import com.hotel.hotel_reservation_system.dto.request.user.UpdateHotelAdminRequest;
import com.hotel.hotel_reservation_system.dto.request.user.UpdateProfileRequest;
import com.hotel.hotel_reservation_system.dto.request.user.UpdateStaffActiveRequest;
import com.hotel.hotel_reservation_system.dto.request.user.UpdateStaffRequest;
import com.hotel.hotel_reservation_system.dto.request.auth.ForgotPasswordRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.user.MyProfileResponse;
import com.hotel.hotel_reservation_system.dto.response.user.UserResponse;
import com.hotel.hotel_reservation_system.enums.RefundStatus;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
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
import com.hotel.hotel_reservation_system.service.AuthService;
import com.hotel.hotel_reservation_system.service.FileStorageService;
import com.hotel.hotel_reservation_system.service.UserService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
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
    private final AuthService authService;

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

        User saved = userRepository.save(user);
        auditService.recordCurrent("STAFF_CREATED", "User", saved.getId(),
                java.util.Map.of(),
                java.util.Map.of(
                        "fullName", saved.getFullName(),
                        "email", saved.getEmail(),
                        "role", saved.getRole().name(),
                        "active", true),
                "Staff account created");
        return userMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> getStaff(
            UserRole role,
            StaffDuty staffDuty,
            Boolean active,
            String search,
            Pageable pageable
    ) {
        Specification<User> spec = (root, query, cb) -> {
            java.util.List<Predicate> predicates = new java.util.ArrayList<>();
            predicates.add(cb.notEqual(root.get("role"), UserRole.CUSTOMER));
            if (role != null) {
                predicates.add(cb.equal(root.get("role"), role));
            }
            if (staffDuty != null) {
                predicates.add(cb.equal(root.get("staffDuty"), staffDuty));
            }
            if (active != null) {
                predicates.add(cb.equal(root.get("active"), active));
            }
            if (search != null && !search.isBlank()) {
                String pattern = "%" + search.trim().toLowerCase() + "%";
                predicates.add(cb.or(
                        cb.like(cb.lower(root.get("fullName")), pattern),
                        cb.like(cb.lower(root.get("email")), pattern)
                ));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Pageable sorted = pageable.getSort().isSorted()
                ? pageable
                : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                        Sort.by(Sort.Direction.ASC, "fullName"));
        Page<User> page = userRepository.findAll(spec, sorted);
        return PageResponse.from(page, userMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getStaffById(Long userId) {
        return userMapper.toResponse(requireStaffAccount(userId));
    }

    @Override
    @Transactional
    public UserResponse updateStaff(Long userId, UpdateStaffRequest request) {
        User user = requireStaffAccount(userId);
        java.util.Map<String, Object> oldValues = new java.util.LinkedHashMap<>();
        java.util.Map<String, Object> newValues = new java.util.LinkedHashMap<>();
        if (request.getFullName() != null) {
            String fullName = request.getFullName().trim();
            if (fullName.isEmpty()) {
                throw new BadRequestException("Full name cannot be blank");
            }
            oldValues.put("fullName", user.getFullName());
            user.setFullName(fullName);
            newValues.put("fullName", fullName);
        }
        if (request.getPhone() != null) {
            oldValues.put("phone", user.getPhone());
            user.setPhone(normalizePhone(request.getPhone()));
            newValues.put("phone", user.getPhone());
        }
        if (request.getStaffDuty() != null) {
            if (user.getRole() != UserRole.STAFF) {
                throw new BadRequestException("staffDuty can only be assigned to STAFF accounts");
            }
            oldValues.put("staffDuty", user.getStaffDuty() != null ? user.getStaffDuty().name() : null);
            user.setStaffDuty(request.getStaffDuty());
            newValues.put("staffDuty", request.getStaffDuty().name());
        }
        User saved = userRepository.save(user);
        auditService.recordCurrent("STAFF_UPDATED", "User", saved.getId(),
                oldValues, newValues, "Staff account updated by admin");
        return userMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public UserResponse updateStaffActive(Long userId, UpdateStaffActiveRequest request) {
        User user = requireStaffAccount(userId);
        boolean active = Boolean.TRUE.equals(request.getActive());
        applyActiveToggle(user, active);
        User saved = userRepository.save(user);
        auditService.recordCurrent(active ? "STAFF_ACTIVATED" : "STAFF_DEACTIVATED", "User", saved.getId(),
                java.util.Map.of("active", !active), java.util.Map.of("active", active),
                active ? "Staff account activated by admin" : "Staff account deactivated by admin");
        return userMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public void requestStaffPasswordReset(Long userId) {
        User user = requireStaffAccount(userId);
        if (!user.isActive()) {
            throw new ConflictException("Account is inactive");
        }
        ForgotPasswordRequest request = new ForgotPasswordRequest();
        request.setEmail(user.getEmail());
        authService.forgotPassword(request);
        auditService.recordCurrent("STAFF_PASSWORD_RESET_REQUESTED", "User", user.getId(),
                java.util.Map.of(), java.util.Map.of(), "Staff password reset email requested by admin");
    }

    @Override
    @Transactional
    public UserResponse createHotelAdmin(CreateHotelAdminRequest request) {
        String email = request.getEmail().trim().toLowerCase();
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Email is already registered");
        }
        User user = new User();
        user.setFullName(request.getFullName().trim());
        user.setEmail(email);
        user.setPhone(normalizePhone(request.getPhone()));
        user.setPasswordHash(passwordEncoder.encode(request.getPassword()));
        user.setRole(UserRole.ADMIN);
        user.setStaffDuty(null);
        user.setActive(true);
        user.setEmailVerified(true);
        User saved = userRepository.save(user);
        auditService.recordCurrent("HOTEL_ADMIN_CREATED", "User", saved.getId(),
                java.util.Map.of(),
                java.util.Map.of(
                        "fullName", saved.getFullName(),
                        "email", saved.getEmail(),
                        "role", "ADMIN",
                        "active", true),
                "Hotel admin account created by super admin");
        return userMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<UserResponse> getHotelAdmins(Boolean active, Pageable pageable) {
        Specification<User> spec = (root, query, cb) -> {
            java.util.List<Predicate> predicates = new java.util.ArrayList<>();
            predicates.add(cb.equal(root.get("role"), UserRole.ADMIN));
            if (active != null) {
                predicates.add(cb.equal(root.get("active"), active));
            }
            return cb.and(predicates.toArray(new Predicate[0]));
        };
        Pageable sorted = pageable.getSort().isSorted()
                ? pageable
                : PageRequest.of(pageable.getPageNumber(), pageable.getPageSize(),
                        Sort.by(Sort.Direction.ASC, "fullName"));
        Page<User> page = userRepository.findAll(spec, sorted);
        return PageResponse.from(page, userMapper::toResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public UserResponse getHotelAdminById(Long userId) {
        return userMapper.toResponse(requireHotelAdminAccount(userId));
    }

    @Override
    @Transactional
    public UserResponse updateHotelAdmin(Long userId, UpdateHotelAdminRequest request) {
        User user = requireHotelAdminAccount(userId);
        java.util.Map<String, Object> oldValues = new java.util.LinkedHashMap<>();
        java.util.Map<String, Object> newValues = new java.util.LinkedHashMap<>();
        if (request.getFullName() != null) {
            String fullName = request.getFullName().trim();
            if (fullName.isEmpty()) {
                throw new BadRequestException("Full name cannot be blank");
            }
            oldValues.put("fullName", user.getFullName());
            user.setFullName(fullName);
            newValues.put("fullName", fullName);
        }
        if (request.getPhone() != null) {
            oldValues.put("phone", user.getPhone());
            user.setPhone(normalizePhone(request.getPhone()));
            newValues.put("phone", user.getPhone());
        }
        User saved = userRepository.save(user);
        auditService.recordCurrent("HOTEL_ADMIN_UPDATED", "User", saved.getId(),
                oldValues, newValues, "Hotel admin account updated by super admin");
        return userMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public UserResponse updateHotelAdminActive(Long userId, UpdateStaffActiveRequest request) {
        User user = requireHotelAdminAccount(userId);
        boolean active = Boolean.TRUE.equals(request.getActive());
        applyActiveToggle(user, active);
        User saved = userRepository.save(user);
        auditService.recordCurrent(active ? "HOTEL_ADMIN_ACTIVATED" : "HOTEL_ADMIN_DEACTIVATED", "User", saved.getId(),
                java.util.Map.of("active", !active), java.util.Map.of("active", active),
                active ? "Hotel admin account activated by super admin" : "Hotel admin account deactivated by super admin");
        return userMapper.toResponse(saved);
    }

    private void applyActiveToggle(User user, boolean active) {
        if (!active) {
            Long currentId = currentUserProvider.requirePrincipal().getId();
            if (currentId.equals(user.getId())) {
                throw new ConflictException("You cannot deactivate your own account");
            }
            if (user.isActive()
                    && (user.getRole() == UserRole.ADMIN || user.getRole() == UserRole.SUPER_ADMIN)
                    && userRepository.countByRoleInAndActiveTrue(
                            List.of(UserRole.ADMIN, UserRole.SUPER_ADMIN)) <= 1) {
                throw new ConflictException("Cannot deactivate the last active admin account");
            }
            user.setActive(false);
            refreshTokenRepository.revokeAllActiveByUser(user, LocalDateTime.now(ZoneOffset.UTC));
        } else {
            user.setActive(true);
        }
    }

    private User requireHotelAdminAccount(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Hotel admin account not found"));
        if (user.getRole() != UserRole.ADMIN) {
            throw new ResourceNotFoundException("Hotel admin account not found");
        }
        return user;
    }

    private User requireStaffAccount(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff account not found"));
        if (user.getRole() == UserRole.CUSTOMER) {
            throw new ResourceNotFoundException("Staff account not found");
        }
        return user;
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
        auditService.recordCurrent("ACCOUNT_DEACTIVATED", "User", user.getId(), java.util.Map.of("active", true), java.util.Map.of("active", false), "Customer self-deactivated account");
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
