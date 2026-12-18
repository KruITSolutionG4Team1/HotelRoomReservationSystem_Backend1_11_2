package com.hotel.hotel_reservation_system.dto.request.payment;

import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class UpdatePaymentStatusRequest {

    @NotNull(message = "Target status is required")
    private PaymentStatus status;

    @Size(max = 255)
    private String reason;
}
