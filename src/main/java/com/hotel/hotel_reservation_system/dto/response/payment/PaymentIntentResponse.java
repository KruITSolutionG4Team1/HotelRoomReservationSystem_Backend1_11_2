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
@Schema(description = "Payment intent response. SUCCESSFUL means PAID internally; this response is always marked simulated.")
public class PaymentIntentResponse {

    private Long paymentId;
    private String bookingReference;
    private BigDecimal amount;
    private String currency;
    private PaymentType paymentType;
    @Schema(description = "Payment method. KHQR is retained for future Bakong integration.", example = "SIMULATED_ONLINE")
    private PaymentMethod paymentMethod;
    @Schema(description = "SUCCESSFUL is the internal PAID state.", example = "PENDING")
    private PaymentStatus paymentStatus;
    private String simulationReference;
    private boolean simulated;
    private String message;
    private LocalDateTime createdAt;
}
