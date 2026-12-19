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
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.FacilityRepository;
import com.hotel.hotel_reservation_system.repository.HotelPhotoRepository;
import com.hotel.hotel_reservation_system.repository.HotelRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CurrentUserProvider;
import com.hotel.hotel_reservation_system.service.AuditService;
import com.hotel.hotel_reservation_system.service.FileStorageService;
import com.hotel.hotel_reservation_system.service.HotelService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.net.URI;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class HotelServiceImpl implements HotelService {

    private static final int SINGLETON_KEY = 1;
    private static final String DEFAULT_HOTEL_NAME = "Hotel";

    private final HotelRepository hotelRepository;
    private final HotelPhotoRepository hotelPhotoRepository;
    private final FacilityRepository facilityRepository;
    private final HotelMapper hotelMapper;
    private final AuditService auditService;
    private final CurrentUserProvider currentUserProvider;
    private final UserRepository userRepository;
    private final FileStorageService fileStorageService;

    @Override
    public PublicHotelResponse getPublicProfile() {
        return hotelMapper.toPublicResponse(getHotel());
    }

    @Override
    public List<FacilityResponse> getPublicFacilities() {
        return getPublicProfile().getFacilities();
    }

    @Override
    public PublicHotelResponse getPublicPolicies() {
        return getPublicProfile();
    }

    @Override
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
        Map<String, Object> before = profileSnapshot(hotel);
        validateImageUrl(request.getLogoUrl(), "Logo URL");
        String oldLogo = hotel.getLogoUrl();
        hotelMapper.updateEntity(hotel, request);
        Hotel saved = hotelRepository.save(hotel);
        if (oldLogo != null && !oldLogo.equals(saved.getLogoUrl())) {
            fileStorageService.deleteByUrl(oldLogo);
        }
        audit("UPDATE_HOTEL_PROFILE", saved.getId(), before, profileSnapshot(saved), "Hotel profile updated");
        return hotelMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public HotelResponse uploadLogo(MultipartFile file) {
        Hotel hotel = getOrCreateHotel();
        Map<String, Object> before = profileSnapshot(hotel);
        String oldLogo = hotel.getLogoUrl();
        String logoUrl = fileStorageService.uploadImage(file, "hotel/logo");
        hotel.setLogoUrl(logoUrl);
        Hotel saved = hotelRepository.save(hotel);
        fileStorageService.deleteByUrl(oldLogo);
        audit("UPLOAD_HOTEL_LOGO", saved.getId(), before, profileSnapshot(saved), "Hotel logo uploaded");
        return hotelMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public HotelResponse updateFacilities(UpdateHotelFacilitiesRequest request) {
        Hotel hotel = getOrCreateHotel();
        Map<String, Object> before = Map.of("facilityIds", hotel.getHotelFacilities().stream()
                .map(hf -> hf.getFacility().getId()).sorted().toList());
        List<Long> ids = request.getFacilityIds().stream().distinct().toList();
        List<Facility> facilities = facilityRepository.findAllById(ids);
        if (facilities.size() != ids.size()) {
            throw new ResourceNotFoundException("One or more facilities were not found");
        }
        if (facilities.stream().anyMatch(facility -> !facility.isActive())) {
            throw new BadRequestException("Inactive facilities cannot be assigned to the hotel profile");
        }
        hotel.setFacilities(new java.util.HashSet<>(facilities));
        Hotel saved = hotelRepository.save(hotel);
        Map<String, Object> after = Map.of("facilityIds", saved.getHotelFacilities().stream()
                .map(hf -> hf.getFacility().getId()).sorted().toList());
        audit("UPDATE_HOTEL_FACILITIES", saved.getId(), before, after, "Hotel facilities updated");
        return hotelMapper.toResponse(saved);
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
        HotelPhoto saved = hotelPhotoRepository.save(photo);
        audit("ADD_HOTEL_IMAGE", saved.getId(), null, imageSnapshot(saved), "Hotel image added");
        return hotelMapper.toImageResponse(saved);
    }

    @Override
    @Transactional
    public HotelImageResponse uploadImage(MultipartFile file, String caption, Integer displayOrder, Boolean primary) {
        Hotel hotel = getOrCreateHotel();
        String imageUrl = fileStorageService.uploadImage(file, "hotel");
        if (Boolean.TRUE.equals(primary)) {
            hotel.getImages().forEach(photo -> photo.setPrimary(false));
        }
        HotelPhoto photo = new HotelPhoto();
        photo.setHotel(hotel);
        photo.setImageUrl(imageUrl);
        photo.setCaption(caption == null || caption.isBlank() ? null : caption.trim());
        photo.setDisplayOrder(displayOrder == null ? 0 : displayOrder);
        photo.setPrimary(Boolean.TRUE.equals(primary));
        hotel.getImages().add(photo);
        HotelPhoto saved = hotelPhotoRepository.save(photo);
        audit("UPLOAD_HOTEL_IMAGE", saved.getId(), null, imageSnapshot(saved), "Hotel image uploaded");
        return hotelMapper.toImageResponse(saved);
    }

    @Override
    @Transactional
    public HotelImageResponse updateImage(Long imageId, HotelImageRequest request) {
        Hotel hotel = getHotel();
        validateImageUrl(request.getImageUrl(), "Image URL");
        HotelPhoto photo = getOwnedImage(hotel, imageId);
        Map<String, Object> before = imageSnapshot(photo);
        if (Boolean.TRUE.equals(request.getPrimary())) {
            hotel.getImages().forEach(existing -> existing.setPrimary(false));
        }
        hotelMapper.applyImageRequest(photo, request);
        HotelPhoto saved = hotelPhotoRepository.save(photo);
        audit("UPDATE_HOTEL_IMAGE", saved.getId(), before, imageSnapshot(saved), "Hotel image updated");
        return hotelMapper.toImageResponse(saved);
    }

    @Override
    @Transactional
    public void deleteImage(Long imageId) {
        Hotel hotel = getHotel();
        HotelPhoto photo = getOwnedImage(hotel, imageId);
        Map<String, Object> before = imageSnapshot(photo);
        String url = photo.getImageUrl();
        hotel.getImages().remove(photo);
        hotelPhotoRepository.delete(photo);
        fileStorageService.deleteByUrl(url);
        audit("DELETE_HOTEL_IMAGE", imageId, before, null, "Hotel image deleted");
    }

    private HotelPhoto getOwnedImage(Hotel hotel, Long imageId) {
        HotelPhoto photo = hotelPhotoRepository.findById(imageId)
                .orElseThrow(() -> new ResourceNotFoundException("Hotel image not found"));
        if (photo.getHotel() == null || !photo.getHotel().getId().equals(hotel.getId())) {
            throw new ResourceNotFoundException("Hotel image not found");
        }
        return photo;
    }

    private Hotel getHotel() {
        return hotelRepository.findFirstBySingletonKeyOrderByIdAsc(SINGLETON_KEY)
                .orElseGet(() -> {
                    Hotel hotel = new Hotel();
                    hotel.setSingletonKey(SINGLETON_KEY);
                    hotel.setHotelName(DEFAULT_HOTEL_NAME);
                    return hotel;
                });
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

    private void audit(String action, Long entityId, Map<String, Object> oldValues,
                       Map<String, Object> newValues, String details) {
        User actor = currentUserProvider.principal()
                .flatMap(p -> userRepository.findById(p.getId()))
                .orElse(null);
        auditService.record(actor, action, "HOTEL_PROFILE", entityId, oldValues, newValues, details);
    }

    private Map<String, Object> profileSnapshot(Hotel hotel) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("hotelName", hotel.getHotelName());
        map.put("description", hotel.getDescription());
        map.put("address", hotel.getAddress());
        map.put("city", hotel.getCity());
        map.put("country", hotel.getCountry());
        map.put("phone", hotel.getPhone());
        map.put("email", hotel.getEmail());
        map.put("website", hotel.getWebsite());
        map.put("checkInTime", hotel.getCheckInTime() == null ? null : hotel.getCheckInTime().toString());
        map.put("checkOutTime", hotel.getCheckOutTime() == null ? null : hotel.getCheckOutTime().toString());
        map.put("taxRate", hotel.getTaxRate());
        map.put("logoUrl", hotel.getLogoUrl());
        return map;
    }

    private Map<String, Object> imageSnapshot(HotelPhoto photo) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("imageUrl", photo.getImageUrl());
        map.put("caption", photo.getCaption());
        map.put("displayOrder", photo.getDisplayOrder());
        map.put("primary", photo.isPrimary());
        return map;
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
