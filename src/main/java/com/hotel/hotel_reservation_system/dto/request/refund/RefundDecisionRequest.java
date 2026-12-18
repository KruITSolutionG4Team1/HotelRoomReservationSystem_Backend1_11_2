package com.hotel.hotel_reservation_system.dto.request.refund;

import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class RefundDecisionRequest {

    @Size(max = 2000)
    private String reason;

    @Size(max = 255)
    private String refundReference;
}
