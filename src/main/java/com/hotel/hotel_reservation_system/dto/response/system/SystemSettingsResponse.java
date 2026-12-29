package com.hotel.hotel_reservation_system.dto.response.system;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SystemSettingsResponse {
    private List<SystemSettingResponse> settings;
    private EmailConfigStatusResponse email;
    private PaymentConfigStatusResponse payment;
}
