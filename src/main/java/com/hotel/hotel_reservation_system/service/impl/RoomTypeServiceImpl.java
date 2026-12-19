package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.request.room.CreateRoomTypeRequest;
import com.hotel.hotel_reservation_system.dto.request.room.RoomTypeImageRequest;
import com.hotel.hotel_reservation_system.dto.request.room.RoomTypeSearchRequest;
import com.hotel.hotel_reservation_system.dto.request.room.UpdateRoomTypeFacilitiesRequest;
import com.hotel.hotel_reservation_system.dto.request.room.UpdateRoomTypeRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomTypeImageResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomTypeResponse;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.mapper.RoomMapper;
import com.hotel.hotel_reservation_system.model.Facility;
import com.hotel.hotel_reservation_system.model.RoomPhoto;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.model.RoomTypeFacility;
import com.hotel.hotel_reservation_system.repository.FacilityRepository;
import com.hotel.hotel_reservation_system.repository.RoomPhotoRepository;
import com.hotel.hotel_reservation_system.repository.RoomRepository;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
import com.hotel.hotel_reservation_system.service.FileStorageService;
import com.hotel.hotel_reservation_system.service.RoomTypeService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RoomTypeServiceImpl implements RoomTypeService {

    private final RoomTypeRepository roomTypeRepository;
    private final RoomRepository roomRepository;
    private final FacilityRepository facilityRepository;
    private final RoomPhotoRepository roomPhotoRepository;
    private final RoomMapper roomMapper;
    private final FileStorageService fileStorageService;

    @Override
    @Transactional
    public RoomTypeResponse create(CreateRoomTypeRequest request) {
        String name = request.getName().trim();
        if (roomTypeRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Room type name already exists");
        }
        RoomType roomType = roomMapper.toEntity(request);
        return roomMapper.toResponse(roomTypeRepository.save(roomType));
    }

    @Override
    public PageResponse<RoomTypeResponse> findAll(RoomTypeSearchRequest request) {
        Page<RoomType> page = roomTypeRepository.findAll(buildSpecification(request), request.toPageable());
        return PageResponse.from(page, roomMapper::toResponse);
    }

    @Override
    public RoomTypeResponse findById(Long id) {
        return roomMapper.toResponse(getEntity(id));
    }

    @Override
    @Transactional
    public RoomTypeResponse update(Long id, UpdateRoomTypeRequest request) {
        RoomType roomType = getEntity(id);
        String name = request.getName().trim();
        if (roomTypeRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("Room type name already exists");
        }
        roomMapper.updateEntity(roomType, request);
        return roomMapper.toResponse(roomType);
    }

    @Override
    @Transactional
    public RoomTypeResponse updateActive(Long id, boolean active) {
        RoomType roomType = getEntity(id);
        if (!active && roomRepository.countByRoomTypeIdAndActiveTrue(id) > 0) {
            throw new ConflictException("Cannot deactivate room type with active rooms; deactivate its rooms first");
        }
        roomType.setActive(active);
        return roomMapper.toResponse(roomType);
    }

    @Override
    @Transactional
    public RoomTypeResponse updateFacilities(Long id, UpdateRoomTypeFacilitiesRequest request) {
        RoomType roomType = getEntity(id);
        List<Long> ids = request.getFacilityIds().stream().distinct().toList();
        List<Facility> facilities = facilityRepository.findAllById(ids);
        if (facilities.size() != ids.size()) {
            throw new ResourceNotFoundException("One or more facilities were not found");
        }
        if (facilities.stream().anyMatch(facility -> !facility.isActive())) {
            throw new BadRequestException("Inactive facilities cannot be assigned");
        }
        roomType.getRoomTypeFacilities().clear();
        for (Facility facility : facilities) {
            roomType.getRoomTypeFacilities().add(new RoomTypeFacility(roomType, facility));
        }
        return roomMapper.toResponse(roomType);
    }

    @Override
    @Transactional
    public RoomTypeImageResponse addImage(Long roomTypeId, RoomTypeImageRequest request) {
        RoomType roomType = getEntity(roomTypeId);
        if (Boolean.TRUE.equals(request.getPrimary())) {
            roomType.getPhotos().forEach(photo -> photo.setPrimary(false));
        }
        RoomPhoto photo = new RoomPhoto();
        photo.setRoomType(roomType);
        roomMapper.applyImageRequest(photo, request);
        roomType.getPhotos().add(photo);
        return roomMapper.toImageResponse(roomPhotoRepository.save(photo));
    }

    @Override
    @Transactional
    public RoomTypeImageResponse updateImage(Long roomTypeId, Long imageId, RoomTypeImageRequest request) {
        RoomType roomType = getEntity(roomTypeId);
        RoomPhoto photo = getOwnedImage(roomTypeId, imageId);
        if (Boolean.TRUE.equals(request.getPrimary())) {
            roomType.getPhotos().forEach(existing -> existing.setPrimary(false));
        }
        roomMapper.applyImageRequest(photo, request);
        return roomMapper.toImageResponse(photo);
    }

    @Override
    @Transactional
    public RoomTypeImageResponse uploadImage(Long roomTypeId, MultipartFile file, String caption, Integer displayOrder, Boolean primary) {
        RoomType roomType = getEntity(roomTypeId);
        String imageUrl = fileStorageService.uploadImage(file, "room-types/" + roomTypeId);
        if (Boolean.TRUE.equals(primary)) {
            roomType.getPhotos().forEach(photo -> photo.setPrimary(false));
        }
        RoomPhoto photo = new RoomPhoto();
        photo.setRoomType(roomType);
        photo.setImageUrl(imageUrl);
        photo.setCaption(caption == null || caption.isBlank() ? null : caption.trim());
        photo.setDisplayOrder(displayOrder == null ? 0 : displayOrder);
        photo.setPrimary(Boolean.TRUE.equals(primary));
        roomType.getPhotos().add(photo);
        return roomMapper.toImageResponse(roomPhotoRepository.save(photo));
    }

    @Override
    @Transactional
    public void deleteImage(Long roomTypeId, Long imageId) {
        RoomType roomType = getEntity(roomTypeId);
        RoomPhoto photo = getOwnedImage(roomTypeId, imageId);
        String url = photo.getImageUrl();
        roomType.getPhotos().remove(photo);
        roomPhotoRepository.delete(photo);
        fileStorageService.deleteByUrl(url);
    }

    private RoomPhoto getOwnedImage(Long roomTypeId, Long imageId) {
        RoomPhoto photo = roomPhotoRepository.findById(imageId)
                .orElseThrow(() -> new ResourceNotFoundException("Room type image not found"));
        if (!photo.getRoomType().getId().equals(roomTypeId)) {
            throw new ResourceNotFoundException("Room type image not found");
        }
        return photo;
    }

    private RoomType getEntity(Long id) {
        return roomTypeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Room type not found with id: " + id));
    }

    private Specification<RoomType> buildSpecification(RoomTypeSearchRequest request) {
        return (root, query, criteriaBuilder) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (request.getActive() != null) {
                predicates.add(criteriaBuilder.equal(root.get("active"), request.getActive()));
            }
            if (request.getCategory() != null) {
                predicates.add(criteriaBuilder.equal(root.get("category"), request.getCategory()));
            }
            if (StringUtils.hasText(request.getKeyword())) {
                String like = "%" + request.getKeyword().trim().toLowerCase() + "%";
                predicates.add(criteriaBuilder.or(
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("name")), like),
                        criteriaBuilder.like(criteriaBuilder.lower(root.get("description")), like)));
            }
            return criteriaBuilder.and(predicates.toArray(new Predicate[0]));
        };
    }
}
