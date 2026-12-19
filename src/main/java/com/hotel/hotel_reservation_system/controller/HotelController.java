package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.hotel.HotelImageRequest;
import com.hotel.hotel_reservation_system.dto.request.hotel.UpdateHotelFacilitiesRequest;
import com.hotel.hotel_reservation_system.dto.request.hotel.UpdateHotelRequest;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.facility.FacilityResponse;
import com.hotel.hotel_reservation_system.dto.response.hotel.HotelImageResponse;
import com.hotel.hotel_reservation_system.dto.response.hotel.HotelResponse;
import com.hotel.hotel_reservation_system.dto.response.hotel.PublicHotelResponse;
import com.hotel.hotel_reservation_system.service.HotelService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;

import java.util.List;

@RestController
@RequestMapping("/api/v1/hotel")
@RequiredArgsConstructor
public class HotelController {

    private final HotelService hotelService;

    @GetMapping("/public")
    public ApiResponse<PublicHotelResponse> getPublicProfile() {
        return ApiResponse.success(hotelService.getPublicProfile());
    }

    @GetMapping("/public/facilities")
    public ApiResponse<List<FacilityResponse>> getPublicFacilities() {
        return ApiResponse.success(hotelService.getPublicFacilities());
    }

    @GetMapping("/public/policies")
    public ApiResponse<PublicHotelResponse> getPublicPolicies() {
        return ApiResponse.success(hotelService.getPublicPolicies());
    }

    @GetMapping("/public/images")
    public ApiResponse<List<HotelImageResponse>> getPublicImages() {
        return ApiResponse.success(hotelService.getPublicImages());
    }

    @GetMapping("/admin/profile")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<HotelResponse> getAdminProfile() {
        return ApiResponse.success(hotelService.getAdminProfile());
    }

    @PutMapping("/admin/profile")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<HotelResponse> updateProfile(@Valid @RequestBody UpdateHotelRequest request) {
        return ApiResponse.success("Hotel profile updated", hotelService.updateProfile(request));
    }

    @PostMapping(value = "/admin/profile/logo", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<HotelResponse> uploadLogo(@RequestParam("file") MultipartFile file) {
        return ApiResponse.success("Hotel logo updated", hotelService.uploadLogo(file));
    }

    @PutMapping("/admin/facilities")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<HotelResponse> updateFacilities(@Valid @RequestBody UpdateHotelFacilitiesRequest request) {
        return ApiResponse.success("Hotel facilities updated", hotelService.updateFacilities(request));
    }

    @PostMapping("/admin/images")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<HotelImageResponse>> addImage(@Valid @RequestBody HotelImageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Hotel image added", hotelService.addImage(request)));
    }

    @PostMapping(value = "/admin/images/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<HotelImageResponse>> uploadImage(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "caption", required = false) String caption,
            @RequestParam(value = "displayOrder", required = false) Integer displayOrder,
            @RequestParam(value = "primary", required = false) Boolean primary) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Hotel image uploaded", hotelService.uploadImage(file, caption, displayOrder, primary)));
    }

    @PutMapping("/admin/images/{imageId}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<HotelImageResponse> updateImage(@PathVariable Long imageId,
                                                       @Valid @RequestBody HotelImageRequest request) {
        return ApiResponse.success("Hotel image updated", hotelService.updateImage(imageId, request));
    }

    @DeleteMapping("/admin/images/{imageId}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<Void> deleteImage(@PathVariable Long imageId) {
        hotelService.deleteImage(imageId);
        return ApiResponse.success("Hotel image deleted", null);
    }
}
