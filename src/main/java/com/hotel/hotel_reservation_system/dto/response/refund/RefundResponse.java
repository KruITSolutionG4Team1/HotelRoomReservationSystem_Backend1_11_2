package com.hotel.hotel_reservation_system.dto.response.refund;

import com.hotel.hotel_reservation_system.enums.RefundStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RefundResponse {

    private Long id;
    private String refundReference;
    private String bookingReference;
    private Long paymentId;
    private BigDecimal amount;
    private String currency;
    private String reason;
    private RefundStatus refundStatus;
    private String requestedBy;
    private String reviewedBy;
    private LocalDateTime reviewedAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
}
