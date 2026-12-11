package com.hotel.hotel_reservation_system.controller;

import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.RestController;

@RestController
@PreAuthorize("hasAnyRole('CUSTOMER','ADMIN','SUPER_ADMIN','STAFF')")
@RequestMapping("/api/v1/service-requests")
public class ServiceRequestController {
}
