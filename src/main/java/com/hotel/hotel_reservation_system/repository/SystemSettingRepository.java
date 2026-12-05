package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.SystemSetting;
import org.springframework.data.jpa.repository.JpaRepository;

public interface SystemSettingRepository extends JpaRepository<SystemSetting, Long> {
}
