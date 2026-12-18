package com.hotel.hotel_reservation_system.dto.request.refund;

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
@Schema(description = "Request to submit a refund request for a collected payment.")
public class CreateRefundRequest {

    @NotBlank(message = "Booking reference is required")
    @Size(max = 50)
    private String bookingReference;

    @NotNull(message = "Payment id is required")
    private Long paymentId;

    @NotNull(message = "Amount is required")
    @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
    @Digits(integer = 12, fraction = 2, message = "Amount must have at most 12 integer and 2 fractional digits")
    private BigDecimal amount;

    @NotBlank(message = "Reason is required")
    @Size(max = 2000)
    private String reason;

    @NotBlank(message = "Request key is required")
    @Pattern(regexp = "^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$",
            message = "Request key must be a UUID")
    @Schema(description = "Client-generated UUID used to prevent duplicate refund requests.",
            example = "33333333-3333-3333-3333-333333333333")
    private String requestKey;
}
