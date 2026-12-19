package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.request.hotel.HotelImageRequest;
import com.hotel.hotel_reservation_system.dto.request.hotel.UpdateHotelFacilitiesRequest;
import com.hotel.hotel_reservation_system.dto.request.hotel.UpdateHotelRequest;
import com.hotel.hotel_reservation_system.dto.response.facility.FacilityResponse;
import com.hotel.hotel_reservation_system.dto.response.hotel.HotelImageResponse;
import com.hotel.hotel_reservation_system.dto.response.hotel.HotelResponse;
import com.hotel.hotel_reservation_system.dto.response.hotel.PublicHotelResponse;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.mapper.HotelMapper;
import com.hotel.hotel_reservation_system.model.Facility;
import com.hotel.hotel_reservation_system.model.Hotel;
import com.hotel.hotel_reservation_system.model.HotelPhoto;
import com.hotel.hotel_reservation_system.repository.FacilityRepository;
import com.hotel.hotel_reservation_system.repository.HotelPhotoRepository;
import com.hotel.hotel_reservation_system.repository.HotelRepository;
import com.hotel.hotel_reservation_system.service.HotelService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.net.URI;
import java.util.List;

@Service
@RequiredArgsConstructor
public class HotelServiceImpl implements HotelService {

    private static final int SINGLETON_KEY = 1;
    private static final String DEFAULT_HOTEL_NAME = "Hotel";

    private final HotelRepository hotelRepository;
    private final HotelPhotoRepository hotelPhotoRepository;
    private final FacilityRepository facilityRepository;
    private final HotelMapper hotelMapper;

    @Override
    @Transactional
    public PublicHotelResponse getPublicProfile() {
        return hotelMapper.toPublicResponse(getOrCreateHotel());
    }

    @Override
    @Transactional
    public List<FacilityResponse> getPublicFacilities() {
        return getPublicProfile().getFacilities();
    }

    @Override
    @Transactional
    public PublicHotelResponse getPublicPolicies() {
        return getPublicProfile();
    }

    @Override
    @Transactional
    public List<HotelImageResponse> getPublicImages() {
        return getPublicProfile().getImages();
    }

    @Override
    @Transactional
    public HotelResponse getAdminProfile() {
        return hotelMapper.toResponse(getOrCreateHotel());
    }

    @Override
    @Transactional
    public HotelResponse updateProfile(UpdateHotelRequest request) {
        Hotel hotel = getOrCreateHotel();
        validateImageUrl(request.getLogoUrl(), "Logo URL");
        hotelMapper.updateEntity(hotel, request);
        return hotelMapper.toResponse(hotelRepository.save(hotel));
    }

    @Override
    @Transactional
    public HotelResponse updateFacilities(UpdateHotelFacilitiesRequest request) {
        Hotel hotel = getOrCreateHotel();
        List<Long> ids = request.getFacilityIds().stream().distinct().toList();
        List<Facility> facilities = facilityRepository.findAllById(ids);
        if (facilities.size() != ids.size()) {
            throw new ResourceNotFoundException("One or more facilities were not found");
        }
        if (facilities.stream().anyMatch(facility -> !facility.isActive())) {
            throw new BadRequestException("Inactive facilities cannot be assigned to the hotel profile");
        }
        hotel.setFacilities(new java.util.HashSet<>(facilities));
        return hotelMapper.toResponse(hotelRepository.save(hotel));
    }

    @Override
    @Transactional
    public HotelImageResponse addImage(HotelImageRequest request) {
        Hotel hotel = getOrCreateHotel();
        validateImageUrl(request.getImageUrl(), "Image URL");
        if (Boolean.TRUE.equals(request.getPrimary())) {
            hotel.getImages().forEach(photo -> photo.setPrimary(false));
        }
        HotelPhoto photo = new HotelPhoto();
        photo.setHotel(hotel);
        hotelMapper.applyImageRequest(photo, request);
        hotel.getImages().add(photo);
        return hotelMapper.toImageResponse(hotelPhotoRepository.save(photo));
    }

    @Override
    @Transactional
    public HotelImageResponse updateImage(Long imageId, HotelImageRequest request) {
        Hotel hotel = getOrCreateHotel();
        validateImageUrl(request.getImageUrl(), "Image URL");
        HotelPhoto photo = getOwnedImage(hotel, imageId);
        if (Boolean.TRUE.equals(request.getPrimary())) {
            hotel.getImages().forEach(existing -> existing.setPrimary(false));
        }
        hotelMapper.applyImageRequest(photo, request);
        return hotelMapper.toImageResponse(photo);
    }

    @Override
    @Transactional
    public void deleteImage(Long imageId) {
        Hotel hotel = getOrCreateHotel();
        HotelPhoto photo = getOwnedImage(hotel, imageId);
        hotel.getImages().remove(photo);
    }

    private HotelPhoto getOwnedImage(Hotel hotel, Long imageId) {
        HotelPhoto photo = hotelPhotoRepository.findById(imageId)
                .orElseThrow(() -> new ResourceNotFoundException("Hotel image not found"));
        if (photo.getHotel() == null || !photo.getHotel().getId().equals(hotel.getId())) {
            throw new ResourceNotFoundException("Hotel image not found");
        }
        return photo;
    }

    private Hotel getOrCreateHotel() {
        return hotelRepository.findFirstBySingletonKeyOrderByIdAsc(SINGLETON_KEY)
                .orElseGet(() -> {
                    Hotel hotel = new Hotel();
                    hotel.setSingletonKey(SINGLETON_KEY);
                    hotel.setHotelName(DEFAULT_HOTEL_NAME);
                    return hotelRepository.save(hotel);
                });
    }

    private void validateImageUrl(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            return;
        }
        String trimmed = value.trim();
        try {
            URI uri = URI.create(trimmed);
            String scheme = uri.getScheme();
            if (scheme == null || (!scheme.equalsIgnoreCase("http") && !scheme.equalsIgnoreCase("https"))) {
                throw new BadRequestException(fieldName + " must be a valid http/https URL");
            }
            if (uri.getHost() == null || uri.getHost().isBlank()) {
                throw new BadRequestException(fieldName + " must be a valid http/https URL");
            }
        } catch (IllegalArgumentException ex) {
            throw new BadRequestException(fieldName + " must be a valid http/https URL");
        }
    }
}
