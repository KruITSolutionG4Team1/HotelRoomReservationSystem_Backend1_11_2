package com.hotel.hotel_reservation_system.dto.request.payment;

import com.hotel.hotel_reservation_system.enums.PaymentMethod;
import com.hotel.hotel_reservation_system.enums.PaymentType;
import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@Schema(description = "Request to record a cash or bank transfer payment. KHQR is reserved for future integration.")
public class CreatePaymentRequest {

    @NotBlank(message = "Booking reference is required")
    @Size(max = 50)
    private String bookingReference;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    @Digits(integer = 12, fraction = 2, message = "Amount must have at most 12 integer and 2 fractional digits")
    private BigDecimal amount;

    @NotNull(message = "Payment method is required")
    @Schema(description = "CASH or BANK_TRANSFER. KHQR is retained for future integration.", example = "CASH")
    private PaymentMethod paymentMethod;

    @NotNull(message = "Payment type is required")
    private PaymentType paymentType;

    @Size(max = 255)
    private String transactionReference;

    @NotBlank(message = "Idempotency key is required")
    @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
            message = "Idempotency key must be a UUID")
    @Schema(description = "Client-generated UUID used to prevent duplicate payment records.",
            example = "11111111-1111-1111-1111-111111111111")
    private String idempotencyKey;
}
