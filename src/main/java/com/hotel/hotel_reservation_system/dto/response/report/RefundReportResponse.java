package com.hotel.hotel_reservation_system.dto.response.report;

import com.hotel.hotel_reservation_system.enums.RefundStatus;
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
public class RefundReportResponse {
    private LocalDateTime from;
    private LocalDateTime to;
    private long total;
    private BigDecimal totalAmount;
    private Map<RefundStatus, AmountSummary> byStatus;
}
