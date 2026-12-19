package com.hotel.hotel_reservation_system.dto.response.hotel;

import com.hotel.hotel_reservation_system.dto.response.facility.FacilityResponse;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalTime;
import java.util.List;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublicHotelResponse {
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
    private String cancellationPolicy;
    private String paymentPolicy;
    private String otherPolicies;
    private String logoUrl;
    @Builder.Default
    private List<FacilityResponse> facilities = List.of();
    @Builder.Default
    private List<HotelImageResponse> images = List.of();
}
