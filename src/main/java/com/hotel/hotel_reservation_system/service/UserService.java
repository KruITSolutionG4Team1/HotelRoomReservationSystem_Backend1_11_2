package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.user.CreateHotelAdminRequest;
import com.hotel.hotel_reservation_system.dto.request.user.CreateStaffRequest;
import com.hotel.hotel_reservation_system.dto.request.user.DeactivateAccountRequest;
import com.hotel.hotel_reservation_system.dto.request.user.UpdateHotelAdminRequest;
import com.hotel.hotel_reservation_system.dto.request.user.UpdateProfileRequest;
import com.hotel.hotel_reservation_system.dto.request.user.UpdateStaffActiveRequest;
import com.hotel.hotel_reservation_system.dto.request.user.UpdateStaffRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.user.MyProfileResponse;
import com.hotel.hotel_reservation_system.dto.response.user.UserResponse;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;

public interface UserService {

    UserResponse createStaff(CreateStaffRequest request);

    PageResponse<UserResponse> getStaff(
            UserRole role,
            StaffDuty staffDuty,
            Boolean active,
            String search,
            Pageable pageable
    );

    UserResponse getStaffById(Long userId);

    UserResponse updateStaff(Long userId, UpdateStaffRequest request);

    UserResponse updateStaffActive(Long userId, UpdateStaffActiveRequest request);

    void requestStaffPasswordReset(Long userId);

    UserResponse createHotelAdmin(CreateHotelAdminRequest request);

    PageResponse<UserResponse> getHotelAdmins(Boolean active, org.springframework.data.domain.Pageable pageable);

    UserResponse getHotelAdminById(Long userId);

    UserResponse updateHotelAdmin(Long userId, UpdateHotelAdminRequest request);

    UserResponse updateHotelAdminActive(Long userId, UpdateStaffActiveRequest request);

    MyProfileResponse getMyProfile();

    MyProfileResponse updateMyProfile(UpdateProfileRequest request);

    MyProfileResponse uploadProfileImage(MultipartFile file);

    void deactivateMyAccount(DeactivateAccountRequest request);

    MyProfileResponse deleteProfileImage();
}
