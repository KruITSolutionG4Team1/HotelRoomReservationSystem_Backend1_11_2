package com.hotel.hotel_reservation_system.dto.response.system;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PaymentConfigStatusResponse {
    private BigDecimal maxPaymentAmount;
    private String simulationMode;
    private long simulationDelayMs;
    private String receiptPrefix;
    private String refundReferencePrefix;
    private String simulationReferencePrefix;
    private boolean nlbankEnabled;
}
