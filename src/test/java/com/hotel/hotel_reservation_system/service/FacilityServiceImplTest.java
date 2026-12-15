package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.facility.CreateFacilityRequest;
import com.hotel.hotel_reservation_system.dto.response.facility.FacilityResponse;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.mapper.FacilityMapper;
import com.hotel.hotel_reservation_system.model.Facility;
import com.hotel.hotel_reservation_system.repository.FacilityRepository;
import com.hotel.hotel_reservation_system.service.impl.FacilityServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class FacilityServiceImplTest {

    @Mock
    private FacilityRepository facilityRepository;
    @Mock
    private FacilityMapper facilityMapper;

    private FacilityServiceImpl facilityService;

    @BeforeEach
    void setUp() {
        facilityService = new FacilityServiceImpl(facilityRepository, facilityMapper);
    }

    @Test
    void createRejectsDuplicateName() {
        CreateFacilityRequest request = new CreateFacilityRequest();
        request.setName("WiFi");
        when(facilityRepository.existsByNameIgnoreCase("WiFi")).thenReturn(true);

        assertThrows(ConflictException.class, () -> facilityService.create(request));
    }

    @Test
    void createSavesAndMaps() {
        CreateFacilityRequest request = new CreateFacilityRequest();
        request.setName("WiFi");
        Facility entity = new Facility();
        FacilityResponse response = FacilityResponse.builder().id(1L).name("WiFi").build();
        when(facilityRepository.existsByNameIgnoreCase("WiFi")).thenReturn(false);
        when(facilityMapper.toEntity(request)).thenReturn(entity);
        when(facilityRepository.save(entity)).thenReturn(entity);
        when(facilityMapper.toResponse(entity)).thenReturn(response);

        FacilityResponse result = facilityService.create(request);

        assertEquals(1L, result.getId());
        verify(facilityRepository).save(entity);
    }

    @Test
    void findAllFiltersByKeyword() {
        Facility wifi = facility("WiFi", "High speed internet");
        Facility tv = facility("Smart TV", "Cable channels");
        when(facilityRepository.findByActiveOrderByNameAsc(true)).thenReturn(List.of(tv, wifi));
        when(facilityMapper.toResponse(wifi)).thenReturn(FacilityResponse.builder().id(1L).name("WiFi").build());

        List<FacilityResponse> result = facilityService.findAll(true, "speed");

        assertEquals(1, result.size());
        assertEquals("WiFi", result.get(0).getName());
    }

    private Facility facility(String name, String description) {
        Facility facility = new Facility();
        facility.setName(name);
        facility.setDescription(description);
        facility.setActive(true);
        return facility;
    }
}
