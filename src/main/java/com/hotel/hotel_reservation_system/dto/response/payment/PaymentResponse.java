package com.hotel.hotel_reservation_system.dto.response.payment;

import com.hotel.hotel_reservation_system.enums.PaymentMethod;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.enums.PaymentType;
import io.swagger.v3.oas.annotations.media.Schema;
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
@Schema(description = "Payment record. SUCCESSFUL means PAID internally; KHQR is reserved for future integration.")
public class PaymentResponse {

    private Long id;
    private String bookingReference;
    private BigDecimal amount;
    private String currency;
    private PaymentType paymentType;
    @Schema(description = "Payment method. KHQR is retained for future Bakong integration.", example = "CASH")
    private PaymentMethod paymentMethod;
    @Schema(description = "SUCCESSFUL is the internal PAID state.", example = "SUCCESSFUL")
    private PaymentStatus paymentStatus;
    private String transactionReference;
    private String receiptNumber;
    private String idempotencyKey;
    private boolean simulated;
    private BigDecimal refundedAmount;
    private String recordedBy;
    private String verifiedBy;
    private LocalDateTime paidAt;
    private LocalDateTime createdAt;
}
