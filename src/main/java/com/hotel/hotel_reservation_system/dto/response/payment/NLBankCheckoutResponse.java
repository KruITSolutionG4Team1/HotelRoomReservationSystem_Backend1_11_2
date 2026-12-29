package com.hotel.hotel_reservation_system.dto.response.payment;

import com.hotel.hotel_reservation_system.enums.PaymentMethod;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "NL Bank sandbox checkout. Show checkoutUrl (or a QR of it) to the customer, "
        + "then verify from the backend before marking the order paid.")
public class NLBankCheckoutResponse {

    private Long paymentId;
    private String bookingReference;
    @Schema(description = "NL Bank payment intent id, saved with the order", example = "01MB03NSWC4KTKS68Q760ZQAFB")
    private String intentId;
    @Schema(description = "Hosted checkout URL — expires 15 minutes after creation")
    private String checkoutUrl;
    private BigDecimal amount;
    private String currency;
    private PaymentMethod paymentMethod;
    private PaymentStatus paymentStatus;
    @Schema(description = "UTC expiry of the checkout session as reported by NL Bank")
    private String expiresAt;
    private String message;
}
