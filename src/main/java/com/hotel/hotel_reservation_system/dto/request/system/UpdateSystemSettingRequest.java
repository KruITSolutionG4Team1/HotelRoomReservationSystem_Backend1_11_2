package com.hotel.hotel_reservation_system.dto.request.system;

import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
public class UpdateSystemSettingRequest {
    @NotNull(message = "settingValue is required")
    private Map<String, Object> settingValue;
}
