package com.hotel.hotel_reservation_system.dto.response.payment;

import com.hotel.hotel_reservation_system.enums.PaymentMethod;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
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
@Schema(description = "Receipt information. SUCCESSFUL means PAID internally; KHQR is reserved for future integration.")
public class ReceiptResponse {

    private String receiptNumber;
    private String hotelName;
    private String hotelAddress;
    private String hotelCity;
    private String hotelCountry;
    private String hotelPhone;
    private String hotelEmail;
    private String bookingReference;
    private BigDecimal amount;
    private String currency;
    @Schema(description = "Payment method. KHQR is retained for future Bakong integration.", example = "CASH")
    private PaymentMethod paymentMethod;
    private String transactionReference;
    @Schema(description = "SUCCESSFUL is the internal PAID state.", example = "SUCCESSFUL")
    private PaymentStatus paymentStatus;
    private LocalDateTime transactionDate;
    private LocalDateTime generatedAt;
    private boolean simulated;
}
