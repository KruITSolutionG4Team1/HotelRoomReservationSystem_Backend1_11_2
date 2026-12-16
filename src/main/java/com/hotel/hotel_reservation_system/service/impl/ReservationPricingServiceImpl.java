package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.config.ReservationPricingProperties;
import com.hotel.hotel_reservation_system.dto.request.reservation.ReservationQuoteRequest;
import com.hotel.hotel_reservation_system.dto.response.reservation.PriceBreakdownResponse;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.model.RoomRateOverride;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.repository.RoomRateOverrideRepository;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
import com.hotel.hotel_reservation_system.service.BookingPolicyService;
import com.hotel.hotel_reservation_system.service.ReservationPricingService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReservationPricingServiceImpl implements ReservationPricingService {

    private final RoomTypeRepository roomTypeRepository;
    private final RoomRateOverrideRepository roomRateOverrideRepository;
    private final ReservationPricingProperties pricingProperties;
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
        Map<LocalDate, BigDecimal> overrideRates = loadOverrideRates(roomTypeId, checkInDate, checkOutDate);
        BigDecimal nightlyRate = null;
        BigDecimal subtotal = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        LocalDate date = checkInDate;
        while (date.isBefore(checkOutDate)) {
            BigDecimal rate = overrideRates.getOrDefault(date, roomType.getBasePrice())
                    .setScale(2, RoundingMode.HALF_UP);
            if (rate.signum() <= 0) {
                throw new BadRequestException("Room rate must be greater than zero");
            }
            if (nightlyRate == null) {
                nightlyRate = rate;
            }
            subtotal = subtotal.add(rate.multiply(BigDecimal.valueOf(roomQuantity)))
                    .setScale(2, RoundingMode.HALF_UP);
            date = date.plusDays(1);
        }

        BigDecimal additionalFees = pricingProperties.getServiceFee().setScale(2, RoundingMode.HALF_UP);
        BigDecimal discountAmount = subtotal.multiply(pricingProperties.getDiscountRate())
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal taxableAmount = subtotal.add(additionalFees).subtract(discountAmount)
                .setScale(2, RoundingMode.HALF_UP);
        if (taxableAmount.signum() < 0) {
            throw new BadRequestException("Discount exceeds the booking subtotal");
        }
        BigDecimal taxAmount = taxableAmount.multiply(pricingProperties.getTaxRate())
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal totalAmount = taxableAmount.add(taxAmount).setScale(2, RoundingMode.HALF_UP);

        return PriceBreakdownResponse.builder()
                .nights(nights)
                .rooms(roomQuantity)
                .nightlyRate(nightlyRate)
                .subtotal(subtotal)
                .additionalFees(additionalFees)
                .discountAmount(discountAmount)
                .taxRate(pricingProperties.getTaxRate())
                .taxAmount(taxAmount)
                .totalAmount(totalAmount)
                .currency(pricingProperties.getCurrency())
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

    private Map<LocalDate, BigDecimal> loadOverrideRates(
            Long roomTypeId,
            LocalDate checkInDate,
            LocalDate checkOutDate
    ) {
        List<RoomRateOverride> overrides = roomRateOverrideRepository.findByRoomTypeIdAndRateDateBetween(
                roomTypeId,
                checkInDate,
                checkOutDate.minusDays(1)
        );
        Map<LocalDate, BigDecimal> rates = new HashMap<>();
        for (RoomRateOverride override : overrides) {
            rates.put(override.getRateDate(), override.getNightlyRate());
        }
        return rates;
    }
}
