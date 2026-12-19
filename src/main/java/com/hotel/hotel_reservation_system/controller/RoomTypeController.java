package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.room.CreateRoomTypeRequest;
import com.hotel.hotel_reservation_system.dto.request.room.RoomTypeImageRequest;
import com.hotel.hotel_reservation_system.dto.request.room.RoomTypeSearchRequest;
import com.hotel.hotel_reservation_system.dto.request.room.UpdateRoomTypeActiveRequest;
import com.hotel.hotel_reservation_system.dto.request.room.UpdateRoomTypeFacilitiesRequest;
import com.hotel.hotel_reservation_system.dto.request.room.UpdateRoomTypeRequest;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomTypeImageResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomTypeResponse;
import com.hotel.hotel_reservation_system.service.RoomTypeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.http.MediaType;

@RestController
@RequestMapping("/api/v1/room-types")
@RequiredArgsConstructor
public class RoomTypeController {

    private final RoomTypeService roomTypeService;

    @PostMapping
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    
    public ResponseEntity<ApiResponse<RoomTypeResponse>> create(@Valid @RequestBody CreateRoomTypeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Room type created", roomTypeService.create(request)));
    }

    @GetMapping
    public ApiResponse<PageResponse<RoomTypeResponse>> findAll(@Valid @ModelAttribute RoomTypeSearchRequest request) {
        return ApiResponse.success(roomTypeService.findAll(request));
    }

    @GetMapping("/{id}")
    public ApiResponse<RoomTypeResponse> findById(@PathVariable Long id) {
        return ApiResponse.success(roomTypeService.findById(id));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<RoomTypeResponse> update(@PathVariable Long id, @Valid @RequestBody UpdateRoomTypeRequest request) {
        return ApiResponse.success("Room type updated", roomTypeService.update(id, request));
    }

    @PatchMapping("/{id}/active")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<RoomTypeResponse> updateActive(@PathVariable Long id, @Valid @RequestBody UpdateRoomTypeActiveRequest request) {
        return ApiResponse.success("Room type status updated", roomTypeService.updateActive(id, request.getActive()));
    }

    @PutMapping("/{id}/facilities")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<RoomTypeResponse> updateFacilities(@PathVariable Long id, @Valid @RequestBody UpdateRoomTypeFacilitiesRequest request) {
        return ApiResponse.success("Room type facilities updated", roomTypeService.updateFacilities(id, request));
    }

    @PostMapping("/{id}/images")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RoomTypeImageResponse>> addImage(@PathVariable Long id, @Valid @RequestBody RoomTypeImageRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Room type image added", roomTypeService.addImage(id, request)));
    }

    @PostMapping(value = "/{id}/images/upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ResponseEntity<ApiResponse<RoomTypeImageResponse>> uploadImage(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "caption", required = false) String caption,
            @RequestParam(value = "displayOrder", required = false) Integer displayOrder,
            @RequestParam(value = "primary", required = false) Boolean primary) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Room type image uploaded", roomTypeService.uploadImage(id, file, caption, displayOrder, primary)));
    }

    @PatchMapping("/{id}/images/{imageId}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<RoomTypeImageResponse> updateImage(@PathVariable Long id, @PathVariable Long imageId, @Valid @RequestBody RoomTypeImageRequest request) {
        return ApiResponse.success("Room type image updated", roomTypeService.updateImage(id, imageId, request));
    }

    @DeleteMapping("/{id}/images/{imageId}")
    @PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
    public ApiResponse<Void> deleteImage(@PathVariable Long id, @PathVariable Long imageId) {
        roomTypeService.deleteImage(id, imageId);
        return ApiResponse.success("Room type image deleted", null);
    }
}
