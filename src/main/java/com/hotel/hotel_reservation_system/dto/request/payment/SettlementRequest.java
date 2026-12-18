package com.hotel.hotel_reservation_system.dto.request.payment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class SettlementRequest {

    @NotBlank(message = "Simulation reference is required")
    @Size(max = 255)
    private String simulationReference;
}
