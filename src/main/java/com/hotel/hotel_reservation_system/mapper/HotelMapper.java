package com.hotel.hotel_reservation_system.mapper;

import com.hotel.hotel_reservation_system.dto.request.hotel.HotelImageRequest;
import com.hotel.hotel_reservation_system.dto.request.hotel.UpdateHotelRequest;
import com.hotel.hotel_reservation_system.dto.response.facility.FacilityResponse;
import com.hotel.hotel_reservation_system.dto.response.hotel.HotelImageResponse;
import com.hotel.hotel_reservation_system.dto.response.hotel.HotelResponse;
import com.hotel.hotel_reservation_system.dto.response.hotel.PublicHotelResponse;
import com.hotel.hotel_reservation_system.model.Facility;
import com.hotel.hotel_reservation_system.model.Hotel;
import com.hotel.hotel_reservation_system.model.HotelPhoto;
import org.springframework.stereotype.Component;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

@Component
public class HotelMapper {

    public void updateEntity(Hotel hotel, UpdateHotelRequest request) {
        hotel.setHotelName(request.getHotelName().trim());
        hotel.setDescription(trimToNull(request.getDescription()));
        hotel.setAddress(trimToNull(request.getAddress()));
        hotel.setCity(trimToNull(request.getCity()));
        hotel.setCountry(trimToNull(request.getCountry()));
        hotel.setPhone(trimToNull(request.getPhone()));
        hotel.setEmail(trimToNull(request.getEmail()));
        hotel.setWebsite(trimToNull(request.getWebsite()));
        hotel.setCheckInTime(request.getCheckInTime());
        hotel.setCheckOutTime(request.getCheckOutTime());
        if (request.getTaxRate() != null) {
            hotel.setTaxRate(request.getTaxRate());
        }
        hotel.setCancellationPolicy(trimToNull(request.getCancellationPolicy()));
        hotel.setPaymentPolicy(trimToNull(request.getPaymentPolicy()));
        hotel.setOtherPolicies(trimToNull(request.getOtherPolicies()));
        hotel.setLogoUrl(trimToNull(request.getLogoUrl()));
    }

    public void applyImageRequest(HotelPhoto photo, HotelImageRequest request) {
        photo.setImageUrl(request.getImageUrl().trim());
        photo.setCaption(trimToNull(request.getCaption()));
        photo.setDisplayOrder(request.getDisplayOrder() == null ? 0 : request.getDisplayOrder());
        photo.setPrimary(Boolean.TRUE.equals(request.getPrimary()));
    }

    public HotelResponse toResponse(Hotel hotel) {
        return HotelResponse.builder()
                .id(hotel.getId())
                .hotelName(hotel.getHotelName())
                .description(hotel.getDescription())
                .address(hotel.getAddress())
                .city(hotel.getCity())
                .country(hotel.getCountry())
                .phone(hotel.getPhone())
                .email(hotel.getEmail())
                .website(hotel.getWebsite())
                .checkInTime(hotel.getCheckInTime())
                .checkOutTime(hotel.getCheckOutTime())
                .taxRate(hotel.getTaxRate())
                .cancellationPolicy(hotel.getCancellationPolicy())
                .paymentPolicy(hotel.getPaymentPolicy())
                .otherPolicies(hotel.getOtherPolicies())
                .logoUrl(hotel.getLogoUrl())
                .facilities(toFacilityResponses(hotel))
                .images(toImageResponses(hotel))
                .createdAt(hotel.getCreatedAt())
                .updatedAt(hotel.getUpdatedAt())
                .build();
    }

    public PublicHotelResponse toPublicResponse(Hotel hotel) {
        return PublicHotelResponse.builder()
                .hotelName(hotel.getHotelName())
                .description(hotel.getDescription())
                .address(hotel.getAddress())
                .city(hotel.getCity())
                .country(hotel.getCountry())
                .phone(hotel.getPhone())
                .email(hotel.getEmail())
                .website(hotel.getWebsite())
                .checkInTime(hotel.getCheckInTime())
                .checkOutTime(hotel.getCheckOutTime())
                .cancellationPolicy(hotel.getCancellationPolicy())
                .paymentPolicy(hotel.getPaymentPolicy())
                .otherPolicies(hotel.getOtherPolicies())
                .logoUrl(hotel.getLogoUrl())
                .facilities(toFacilityResponses(hotel))
                .images(toImageResponses(hotel))
                .build();
    }

    public HotelImageResponse toImageResponse(HotelPhoto photo) {
        return HotelImageResponse.builder()
                .id(photo.getId())
                .imageUrl(photo.getImageUrl())
                .caption(photo.getCaption())
                .displayOrder(photo.getDisplayOrder())
                .primary(photo.isPrimary())
                .createdAt(photo.getCreatedAt())
                .build();
    }

    private List<FacilityResponse> toFacilityResponses(Hotel hotel) {
        return hotel.getHotelFacilities().stream()
                .map(hf -> hf.getFacility())
                .filter(Objects::nonNull)
                .filter(Facility::isActive)
                .sorted(Comparator.comparing(Facility::getName, Comparator.nullsLast(String::compareToIgnoreCase)))
                .map(this::toFacilityResponse)
                .toList();
    }

    private FacilityResponse toFacilityResponse(Facility facility) {
        return FacilityResponse.builder()
                .id(facility.getId())
                .name(facility.getName())
                .description(facility.getDescription())
                .icon(facility.getIcon())
                .active(facility.isActive())
                .createdAt(facility.getCreatedAt())
                .build();
    }

    private List<HotelImageResponse> toImageResponses(Hotel hotel) {
        return hotel.getImages().stream()
                .sorted(Comparator.comparing(HotelPhoto::getDisplayOrder, Comparator.nullsLast(Integer::compareTo))
                        .thenComparing(HotelPhoto::getId, Comparator.nullsLast(Long::compareTo)))
                .map(this::toImageResponse)
                .toList();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
