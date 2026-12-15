package com.hotel.hotel_reservation_system.dto.response.reservation;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PriceBreakdownResponse {

    private Integer nights;
    private Integer rooms;
    private BigDecimal nightlyRate;
    private BigDecimal subtotal;
    private BigDecimal additionalFees;
    private BigDecimal discountAmount;
    private BigDecimal taxRate;
    private BigDecimal taxAmount;
    private BigDecimal totalAmount;
    private String currency;
}
