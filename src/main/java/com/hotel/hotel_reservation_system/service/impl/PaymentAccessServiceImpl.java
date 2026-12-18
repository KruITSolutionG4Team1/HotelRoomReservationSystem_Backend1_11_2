package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.ForbiddenException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CurrentUserProvider;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.service.PaymentAccessService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PaymentAccessServiceImpl implements PaymentAccessService {

    private final CurrentUserProvider currentUserProvider;
    private final UserRepository userRepository;

    @Override
    public CustomUserDetails requirePrincipal() {
        return currentUserProvider.principal()
                .orElseThrow(() -> new ForbiddenException("Authentication required"));
    }

    @Override
    public User requireUser(CustomUserDetails principal) {
        return userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Authenticated user not found"));
    }

    @Override
    public boolean isCustomer(CustomUserDetails principal) {
        return principal.getRole() == UserRole.CUSTOMER;
    }

    @Override
    public boolean isOperationalStaff(CustomUserDetails principal) {
        return isAdmin(principal) || isStaffWithDuty(principal, StaffDuty.FRONT_DESK);
    }

    @Override
    public void requireOperationalStaff(CustomUserDetails principal) {
        if (!isOperationalStaff(principal)) {
            throw new ForbiddenException("Front desk staff or admin access required");
        }
    }

    @Override
    public void requireAdmin(CustomUserDetails principal) {
        if (!isAdmin(principal)) {
            throw new ForbiddenException("Admin access required");
        }
    }

    @Override
    public void requireCanView(Reservation reservation, CustomUserDetails principal) {
        if (isOperationalStaff(principal)
                || isStaffWithDuty(principal, StaffDuty.HOUSEKEEPING)
                || isOwner(reservation, principal)) {
            return;
        }
        throw new ForbiddenException("You cannot access payments for this reservation");
    }

    @Override
    public void requireCanPay(Reservation reservation, CustomUserDetails principal) {
        if (isOperationalStaff(principal) || isOwner(reservation, principal)) {
            return;
        }
        throw new ForbiddenException("You cannot pay for this reservation");
    }

    private boolean isAdmin(CustomUserDetails principal) {
        return principal.getRole() == UserRole.ADMIN || principal.getRole() == UserRole.SUPER_ADMIN;
    }

    private boolean isStaffWithDuty(CustomUserDetails principal, StaffDuty duty) {
        return principal.getRole() == UserRole.STAFF && principal.getDuty() == duty;
    }

    private boolean isOwner(Reservation reservation, CustomUserDetails principal) {
        return isCustomer(principal) && reservation.getCustomer().getId().equals(principal.getId());
    }
}
