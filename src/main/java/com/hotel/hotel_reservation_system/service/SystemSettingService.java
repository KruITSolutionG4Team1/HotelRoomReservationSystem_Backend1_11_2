package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.response.system.SystemSettingResponse;
import com.hotel.hotel_reservation_system.dto.response.system.SystemSettingsResponse;

import java.util.Map;

public interface SystemSettingService {

    SystemSettingsResponse getAll();

    SystemSettingResponse update(String settingKey, Map<String, Object> settingValue);
}
