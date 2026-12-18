package com.hotel.hotel_reservation_system.config;

import com.hotel.hotel_reservation_system.enums.SimulationMode;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;

@Getter
@Setter
@Component
@Validated
@ConfigurationProperties(prefix = "app.payment")
public class PaymentProperties {

    @NotBlank
    @Pattern(regexp = "^[A-Z0-9]{2,12}$")
    private String receiptPrefix = "RCPT";

    @NotBlank
    @Pattern(regexp = "^[A-Z0-9]{2,12}$")
    private String refundReferencePrefix = "RFND";

    @NotBlank
    @Pattern(regexp = "^[A-Z0-9]{2,12}$")
    private String simulationReferencePrefix = "SIM";

    @DecimalMin(value = "0.01")
    private BigDecimal maxPaymentAmount = new BigDecimal("1000000.00");

    @NotNull
    private SimulationMode simulationMode = SimulationMode.APPROVE;

    @Min(0)
    private long simulationDelayMs = 0;
}
