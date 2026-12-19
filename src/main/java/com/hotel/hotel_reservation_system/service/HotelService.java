package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.hotel.HotelImageRequest;
import com.hotel.hotel_reservation_system.dto.request.hotel.UpdateHotelFacilitiesRequest;
import com.hotel.hotel_reservation_system.dto.request.hotel.UpdateHotelRequest;
import com.hotel.hotel_reservation_system.dto.response.facility.FacilityResponse;
import com.hotel.hotel_reservation_system.dto.response.hotel.HotelImageResponse;
import com.hotel.hotel_reservation_system.dto.response.hotel.HotelResponse;
import com.hotel.hotel_reservation_system.dto.response.hotel.PublicHotelResponse;

import java.util.List;

import org.springframework.web.multipart.MultipartFile;

public interface HotelService {

    PublicHotelResponse getPublicProfile();

    List<FacilityResponse> getPublicFacilities();

    PublicHotelResponse getPublicPolicies();

    List<HotelImageResponse> getPublicImages();

    HotelResponse getAdminProfile();

    HotelResponse updateProfile(UpdateHotelRequest request);

    HotelResponse uploadLogo(MultipartFile file);

    HotelResponse updateFacilities(UpdateHotelFacilitiesRequest request);

    HotelImageResponse addImage(HotelImageRequest request);

    HotelImageResponse uploadImage(MultipartFile file, String caption, Integer displayOrder, Boolean primary);

    HotelImageResponse updateImage(Long imageId, HotelImageRequest request);

    void deleteImage(Long imageId);
}
