package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.User;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import com.hotel.hotel_reservation_system.enums.UserRole;
import java.time.LocalDateTime;
import java.util.List;

public interface UserRepository extends JpaRepository<User, Long>,
        org.springframework.data.jpa.repository.JpaSpecificationExecutor<User> {

    long countByRoleInAndActiveTrue(java.util.Collection<com.hotel.hotel_reservation_system.enums.UserRole> roles);

    long countByRoleAndActiveTrue(com.hotel.hotel_reservation_system.enums.UserRole role);

    long countByRoleNot(com.hotel.hotel_reservation_system.enums.UserRole role);

    long countByRoleAndStaffDutyAndActiveTrue(com.hotel.hotel_reservation_system.enums.UserRole role,
                                              com.hotel.hotel_reservation_system.enums.StaffDuty staffDuty);
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    List<User> findByEmailVerifiedFalseAndRoleAndCreatedAtBefore(UserRole role, LocalDateTime createdBefore);
}
