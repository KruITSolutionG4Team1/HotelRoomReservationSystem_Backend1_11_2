package com.hotel.hotel_reservation_system.dto.response.system;

import com.hotel.hotel_reservation_system.model.SystemSetting;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SystemSettingResponse {
    private String settingKey;
    private Map<String, Object> settingValue;
    private String category;
    private String description;
    private boolean isPublic;
    private LocalDateTime updatedAt;

    public static SystemSettingResponse from(SystemSetting setting) {
        return new SystemSettingResponse(
                setting.getSettingKey(),
                setting.getSettingValue(),
                setting.getCategory(),
                setting.getDescription(),
                setting.isPublic(),
                setting.getUpdatedAt()
        );
    }
}
