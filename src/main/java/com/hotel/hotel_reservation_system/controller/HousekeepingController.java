package com.hotel.hotel_reservation_system.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN') or (hasRole('STAFF') and hasAuthority('DUTY_HOUSEKEEPING'))")
@RequestMapping("/api/v1/housekeeping")
public class HousekeepingController {
}
