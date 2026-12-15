package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.availability.AvailabilitySearchRequest;
import com.hotel.hotel_reservation_system.dto.response.availability.AvailabilityInfoResponse;
import com.hotel.hotel_reservation_system.dto.response.availability.AvailabilitySearchResponse;
import com.hotel.hotel_reservation_system.dto.response.availability.AvailableRoomTypeResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.PriceBreakdownResponse;
import com.hotel.hotel_reservation_system.dto.response.room.RoomTypeResponse;
import com.hotel.hotel_reservation_system.mapper.AvailabilityMapper;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.RoomRepository;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
import com.hotel.hotel_reservation_system.service.impl.AvailabilityServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertSame;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AvailabilityServiceImplTest {

    @Mock
    private RoomTypeRepository roomTypeRepository;
    @Mock
    private RoomRepository roomRepository;
    @Mock
    private ReservationRepository reservationRepository;
    @Mock
    private AvailabilityMapper availabilityMapper;
    @Mock
    private BookingPolicyService bookingPolicyService;
    @Mock
    private ReservationPricingService reservationPricingService;

    @InjectMocks
    private AvailabilityServiceImpl availabilityService;

    @Test
    void searchReturnsOnlyRoomTypesWithEnoughAvailableRooms() {
        RoomType roomType = roomType();
        AvailabilitySearchRequest request = searchRequest();
        PriceBreakdownResponse price = price();
        AvailableRoomTypeResponse available = AvailableRoomTypeResponse.builder()
                .roomType(RoomTypeResponse.builder().id(1L).name("Deluxe King").build())
                .availableRooms(2)
                .price(price)
                .build();
        AvailabilitySearchResponse expected = AvailabilitySearchResponse.builder()
                .roomTypes(List.of(available))
                .build();

        when(roomTypeRepository.findAll()).thenReturn(List.of(roomType));
        when(roomRepository.countEligibleRooms(eq(1L), anyCollection())).thenReturn(3L);
        when(reservationRepository.sumBlockingRoomQuantity(
                eq(1L),
                anyCollection(),
                eq(request.getCheckInDate()),
                eq(request.getCheckOutDate()),
                any(LocalDateTime.class)
        )).thenReturn(1L);
        when(reservationPricingService.calculatePrice(
                1L,
                request.getCheckInDate(),
                request.getCheckOutDate(),
                1
        )).thenReturn(price);
        when(availabilityMapper.toAvailableRoomType(roomType, 2L, price)).thenReturn(available);
        when(availabilityMapper.toSearchResponse(request, 2, List.of(available))).thenReturn(expected);

        assertSame(expected, availabilityService.search(request));
    }

    @Test
    void getAvailabilitySubtractsBlockingReservations() {
        RoomType roomType = roomType();
        LocalDate checkInDate = LocalDate.now(ZoneOffset.UTC).plusDays(1);
        LocalDate checkOutDate = checkInDate.plusDays(2);
        AvailabilityInfoResponse expected = AvailabilityInfoResponse.builder()
                .roomTypeId(1L)
                .checkInDate(checkInDate)
                .checkOutDate(checkOutDate)
                .eligibleRooms(5)
                .blockingRoomQuantity(2)
                .availableRooms(3)
                .build();

        when(roomTypeRepository.findById(1L)).thenReturn(Optional.of(roomType));
        when(roomRepository.countEligibleRooms(eq(1L), anyCollection())).thenReturn(5L);
        when(reservationRepository.sumBlockingRoomQuantity(
                eq(1L),
                anyCollection(),
                eq(checkInDate),
                eq(checkOutDate),
                any(LocalDateTime.class)
        )).thenReturn(2L);
        when(availabilityMapper.toAvailabilityInfo(1L, checkInDate, checkOutDate, 5L, 2L, 3L))
                .thenReturn(expected);

        assertSame(expected, availabilityService.getAvailability(1L, checkInDate, checkOutDate));
    }

    private RoomType roomType() {
        RoomType roomType = new RoomType();
        roomType.setId(1L);
        roomType.setName("Deluxe King");
        roomType.setBasePrice(new BigDecimal("100.00"));
        roomType.setMaxOccupancy(4);
        roomType.setActive(true);
        return roomType;
    }

    private AvailabilitySearchRequest searchRequest() {
        AvailabilitySearchRequest request = new AvailabilitySearchRequest();
        request.setCheckInDate(LocalDate.now(ZoneOffset.UTC).plusDays(1));
        request.setCheckOutDate(LocalDate.now(ZoneOffset.UTC).plusDays(3));
        request.setAdults(2);
        request.setChildren(0);
        request.setRoomQuantity(1);
        return request;
    }

    private PriceBreakdownResponse price() {
        return PriceBreakdownResponse.builder()
                .nights(2)
                .rooms(1)
                .nightlyRate(new BigDecimal("100.00"))
                .subtotal(new BigDecimal("200.00"))
                .additionalFees(BigDecimal.ZERO)
                .discountAmount(BigDecimal.ZERO)
                .taxRate(new BigDecimal("0.10"))
                .taxAmount(new BigDecimal("20.00"))
                .totalAmount(new BigDecimal("220.00"))
                .currency("USD")
                .build();
    }
}
