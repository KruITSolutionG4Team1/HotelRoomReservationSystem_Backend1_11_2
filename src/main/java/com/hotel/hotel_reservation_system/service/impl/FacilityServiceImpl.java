package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.request.facility.CreateFacilityRequest;
import com.hotel.hotel_reservation_system.dto.request.facility.UpdateFacilityRequest;
import com.hotel.hotel_reservation_system.dto.response.facility.FacilityResponse;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.mapper.FacilityMapper;
import com.hotel.hotel_reservation_system.model.Facility;
import com.hotel.hotel_reservation_system.repository.FacilityRepository;
import com.hotel.hotel_reservation_system.service.FacilityService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class FacilityServiceImpl implements FacilityService {

    private final FacilityRepository facilityRepository;
    private final FacilityMapper facilityMapper;

    @Override
    @Transactional
    public FacilityResponse create(CreateFacilityRequest request) {
        String name = request.getName().trim();
        if (facilityRepository.existsByNameIgnoreCase(name)) {
            throw new ConflictException("Facility name already exists");
        }
        Facility facility = facilityMapper.toEntity(request);
        return facilityMapper.toResponse(facilityRepository.save(facility));
    }

    @Override
    public List<FacilityResponse> findAll(Boolean active, String keyword) {
        List<Facility> facilities = active == null
                ? facilityRepository.findAllByOrderByNameAsc()
                : facilityRepository.findByActiveOrderByNameAsc(active);
        String term = StringUtils.hasText(keyword) ? keyword.trim().toLowerCase(Locale.ROOT) : null;
        return facilities.stream()
                .filter(facility -> term == null || matches(facility, term))
                .map(facilityMapper::toResponse)
                .toList();
    }

    @Override
    public FacilityResponse findById(Long id) {
        return facilityMapper.toResponse(getEntity(id));
    }

    @Override
    @Transactional
    public FacilityResponse update(Long id, UpdateFacilityRequest request) {
        Facility facility = getEntity(id);
        String name = request.getName().trim();
        if (facilityRepository.existsByNameIgnoreCaseAndIdNot(name, id)) {
            throw new ConflictException("Facility name already exists");
        }
        facilityMapper.updateEntity(facility, request);
        return facilityMapper.toResponse(facility);
    }

    @Override
    @Transactional
    public FacilityResponse updateActive(Long id, boolean active) {
        Facility facility = getEntity(id);
        facility.setActive(active);
        return facilityMapper.toResponse(facility);
    }

    private boolean matches(Facility facility, String term) {
        return facility.getName().toLowerCase(Locale.ROOT).contains(term)
                || (facility.getDescription() != null
                        && facility.getDescription().toLowerCase(Locale.ROOT).contains(term));
    }

    private Facility getEntity(Long id) {
        return facilityRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Facility not found with id: " + id));
    }
}
