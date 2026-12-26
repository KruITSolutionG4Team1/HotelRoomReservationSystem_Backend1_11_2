package com.hotel.hotel_reservation_system.dto.response.report;

import com.hotel.hotel_reservation_system.enums.PaymentMethod;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RevenueReportResponse {
    private LocalDateTime from;
    private LocalDateTime to;
    private BigDecimal grossCollected;
    private BigDecimal processedRefunds;
    private BigDecimal netRevenue;
    private long paymentCount;
    private long refundCount;
    private Map<PaymentMethod, AmountSummary> byMethod;
}
