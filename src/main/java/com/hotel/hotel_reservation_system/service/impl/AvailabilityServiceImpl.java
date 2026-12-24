package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.request.availability.AvailabilitySearchRequest;
import com.hotel.hotel_reservation_system.dto.response.availability.AvailabilityInfoResponse;
import com.hotel.hotel_reservation_system.dto.response.availability.AvailabilitySearchResponse;
import com.hotel.hotel_reservation_system.dto.response.availability.AvailableRoomTypeResponse;
import com.hotel.hotel_reservation_system.dto.response.reservation.PriceBreakdownResponse;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.mapper.AvailabilityMapper;
import com.hotel.hotel_reservation_system.model.Facility;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.RoomRepository;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
import com.hotel.hotel_reservation_system.service.AvailabilityService;
import com.hotel.hotel_reservation_system.service.BookingPolicyService;
import com.hotel.hotel_reservation_system.service.ReservationPricingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AvailabilityServiceImpl implements AvailabilityService {

    private final RoomTypeRepository roomTypeRepository;
    private final RoomRepository roomRepository;
    private final ReservationRepository reservationRepository;
    private final AvailabilityMapper availabilityMapper;
    private final BookingPolicyService bookingPolicyService;
    private final ReservationPricingService reservationPricingService;

    @Override
    public AvailabilitySearchResponse search(AvailabilitySearchRequest request) {
        bookingPolicyService.validateStayDates(request.getCheckInDate(), request.getCheckOutDate());
        bookingPolicyService.validateGuestCounts(request.getAdults(), request.getChildren());
        bookingPolicyService.validateRoomQuantity(request.getRoomQuantity());

        int guestCount = request.getAdults() + request.getChildren();
        Set<Long> facilityIds = request.getFacilityIds() == null
                ? Set.of()
                : new HashSet<>(request.getFacilityIds());

        List<AvailableRoomTypeResponse> roomTypes = roomTypeRepository.findAll().stream()
                .filter(RoomType::isActive)
                .filter(roomType -> request.getRoomTypeId() == null || roomType.getId().equals(request.getRoomTypeId()))
                .filter(roomType -> request.getCategory() == null || roomType.getCategory() == request.getCategory())
                .filter(roomType -> roomType.getMaxOccupancy() != null && guestCount <= roomType.getMaxOccupancy())
                .filter(roomType -> hasFacilities(roomType, facilityIds))
                .map(roomType -> toAvailableRoomType(
                        roomType,
                        request.getCheckInDate(),
                        request.getCheckOutDate(),
                        request.getRoomQuantity()
                ))
                .filter(response -> response.getAvailableRooms() >= request.getRoomQuantity())
                .sorted(Comparator.comparing(
                        (AvailableRoomTypeResponse response) -> response.getRoomType().getBasePrice(),
                        Comparator.nullsLast(BigDecimal::compareTo)
                ).thenComparing((AvailableRoomTypeResponse response) -> response.getRoomType().getName()))
                .toList();

        int totalNights = (int) ChronoUnit.DAYS.between(request.getCheckInDate(), request.getCheckOutDate());
        return availabilityMapper.toSearchResponse(request, totalNights, roomTypes);
    }

    @Override
    public AvailabilityInfoResponse getAvailability(
            Long roomTypeId,
            LocalDate checkInDate,
            LocalDate checkOutDate
    ) {
        return getAvailability(roomTypeId, checkInDate, checkOutDate, null);
    }

    @Override
    public AvailabilityInfoResponse getAvailability(
            Long roomTypeId,
            LocalDate checkInDate,
            LocalDate checkOutDate,
            Long excludeReservationId
    ) {
        bookingPolicyService.validateStayDates(checkInDate, checkOutDate);

        RoomType roomType = roomTypeRepository.findById(roomTypeId)
                .orElseThrow(() -> new ResourceNotFoundException("Room type not found"));

        long eligibleRooms = roomRepository.countEligibleRooms(
                roomType.getId(),
                BookingPolicyService.blockingRoomStatuses(checkInDate)
        );
        long blockingRoomQuantity = excludeReservationId == null
                ? blockingRoomQuantity(roomType.getId(), checkInDate, checkOutDate)
                : blockingRoomQuantityExcluding(roomType.getId(), excludeReservationId, checkInDate, checkOutDate);
        long availableRooms = Math.max(0L, eligibleRooms - blockingRoomQuantity);

        return availabilityMapper.toAvailabilityInfo(
                roomType.getId(),
                checkInDate,
                checkOutDate,
                eligibleRooms,
                blockingRoomQuantity,
                availableRooms
        );
    }

    private AvailableRoomTypeResponse toAvailableRoomType(
            RoomType roomType,
            LocalDate checkInDate,
            LocalDate checkOutDate,
            Integer roomQuantity
    ) {
        long eligibleRooms = roomRepository.countEligibleRooms(
                roomType.getId(),
                BookingPolicyService.blockingRoomStatuses(checkInDate)
        );
        long blockingRoomQuantity = blockingRoomQuantity(roomType.getId(), checkInDate, checkOutDate);
        long availableRooms = Math.max(0L, eligibleRooms - blockingRoomQuantity);
        PriceBreakdownResponse price = reservationPricingService.calculatePrice(
                roomType.getId(),
                checkInDate,
                checkOutDate,
                roomQuantity
        );
        return availabilityMapper.toAvailableRoomType(roomType, availableRooms, price);
    }

    private boolean hasFacilities(RoomType roomType, Set<Long> facilityIds) {
        if (facilityIds.isEmpty()) {
            return true;
        }
        Set<Long> actual = roomType.getFacilities().stream()
                .map(Facility::getId)
                .collect(Collectors.toSet());
        return actual.containsAll(facilityIds);
    }

    private long blockingRoomQuantity(Long roomTypeId, LocalDate checkInDate, LocalDate checkOutDate) {
        Long blocked = reservationRepository.sumBlockingRoomQuantity(
                roomTypeId,
                BookingPolicyService.blockingReservationStatuses(),
                checkInDate,
                checkOutDate,
                LocalDateTime.now(ZoneOffset.UTC)
        );
        return blocked == null ? 0L : blocked;
    }

    private long blockingRoomQuantityExcluding(Long roomTypeId, Long excludeReservationId, LocalDate checkInDate, LocalDate checkOutDate) {
        Long blocked = reservationRepository.sumBlockingRoomQuantityExcludingReservation(
                roomTypeId,
                excludeReservationId,
                BookingPolicyService.blockingReservationStatuses(),
                checkInDate,
                checkOutDate,
                LocalDateTime.now(ZoneOffset.UTC)
        );
        return blocked == null ? 0L : blocked;
    }
}
