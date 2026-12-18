package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;

public interface PaymentAccessService {

    CustomUserDetails requirePrincipal();

    User requireUser(CustomUserDetails principal);

    boolean isCustomer(CustomUserDetails principal);

    boolean isOperationalStaff(CustomUserDetails principal);

    void requireOperationalStaff(CustomUserDetails principal);

    void requireAdmin(CustomUserDetails principal);

    void requireCanView(Reservation reservation, CustomUserDetails principal);

    void requireCanPay(Reservation reservation, CustomUserDetails principal);
}
