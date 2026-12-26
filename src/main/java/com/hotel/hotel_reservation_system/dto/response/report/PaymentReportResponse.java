package com.hotel.hotel_reservation_system.dto.response.report;

import com.hotel.hotel_reservation_system.enums.PaymentMethod;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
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
public class PaymentReportResponse {
    private LocalDateTime from;
    private LocalDateTime to;
    private long total;
    private BigDecimal totalAmount;
    private Map<PaymentStatus, AmountSummary> byStatus;
    private Map<PaymentMethod, AmountSummary> byMethod;
}
