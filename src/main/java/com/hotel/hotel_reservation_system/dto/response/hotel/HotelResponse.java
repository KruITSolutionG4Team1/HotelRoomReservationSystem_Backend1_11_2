package com.hotel.hotel_reservation_system.dto.response.hotel;

import com.hotel.hotel_reservation_system.dto.response.facility.FacilityResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HotelResponse {
    private Long id;
    private String hotelName;
    private String description;
    private String address;
    private String city;
    private String country;
    private String phone;
    private String email;
    private String website;
    private LocalTime checkInTime;
    private LocalTime checkOutTime;
    private BigDecimal taxRate;
    private String cancellationPolicy;
    private String paymentPolicy;
    private String otherPolicies;
    private String logoUrl;
    @Builder.Default
    private List<FacilityResponse> facilities = List.of();
    @Builder.Default
    private List<HotelImageResponse> images = List.of();
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
