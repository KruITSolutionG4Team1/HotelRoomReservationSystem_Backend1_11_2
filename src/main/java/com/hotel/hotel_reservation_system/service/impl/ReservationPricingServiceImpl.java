package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationQuoteRequest;
import com.hotel.hotel_reservation_system.dto.response.reservation.PriceBreakdownResponse;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
import com.hotel.hotel_reservation_system.service.BookingPolicyService;
import com.hotel.hotel_reservation_system.service.ReservationPricingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReservationPricingServiceImpl implements ReservationPricingService {

    private static final BigDecimal TAX_RATE = new BigDecimal("0.10");
    private static final String CURRENCY = "USD";

    private final RoomTypeRepository roomTypeRepository;
    private final BookingPolicyService bookingPolicyService;

    @Override
    public PriceBreakdownResponse calculatePrice(
            Long roomTypeId,
            LocalDate checkInDate,
            LocalDate checkOutDate,
            Integer roomQuantity
    ) {
        bookingPolicyService.validateStayDates(checkInDate, checkOutDate);
        bookingPolicyService.validateRoomQuantity(roomQuantity);

        RoomType roomType = roomTypeRepository.findById(roomTypeId)
                .orElseThrow(() -> new ResourceNotFoundException("Room type not found"));
        if (!roomType.isActive()) {
            throw new BadRequestException("Room type is not active");
        }
        if (roomType.getBasePrice() == null || roomType.getBasePrice().signum() <= 0) {
            throw new BadRequestException("Room type base price is not configured");
        }

        int nights = (int) java.time.temporal.ChronoUnit.DAYS.between(checkInDate, checkOutDate);
        BigDecimal nightlyRate = roomType.getBasePrice().setScale(2, RoundingMode.HALF_UP);
        BigDecimal subtotal = nightlyRate.multiply(BigDecimal.valueOf(roomQuantity))
                .multiply(BigDecimal.valueOf(nights))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal taxAmount = subtotal.multiply(TAX_RATE).setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = subtotal.add(taxAmount).setScale(2, RoundingMode.HALF_UP);

        return PriceBreakdownResponse.builder()
                .nights(nights)
                .rooms(roomQuantity)
                .nightlyRate(nightlyRate)
                .subtotal(subtotal)
                .additionalFees(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .discountAmount(BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP))
                .taxRate(TAX_RATE)
                .taxAmount(taxAmount)
                .totalAmount(totalAmount)
                .currency(CURRENCY)
                .build();
    }

    @Override
    public PriceBreakdownResponse quote(ReservationQuoteRequest request) {
        bookingPolicyService.validateGuestCounts(request.getAdults(), request.getChildren());
        return calculatePrice(
                request.getRoomTypeId(),
                request.getCheckInDate(),
                request.getCheckOutDate(),
                request.getRoomQuantity()
        );
    }
}
