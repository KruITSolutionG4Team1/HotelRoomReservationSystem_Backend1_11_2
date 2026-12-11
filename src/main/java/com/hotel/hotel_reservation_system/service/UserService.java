package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.user.CreateStaffRequest;
import com.hotel.hotel_reservation_system.dto.response.user.UserResponse;

public interface UserService {
    UserResponse createStaff(CreateStaffRequest request);
}
