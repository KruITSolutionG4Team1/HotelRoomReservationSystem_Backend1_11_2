package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.model.RoomRateOverride;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface RoomRateOverrideRepository extends JpaRepository<RoomRateOverride, Long> {

    List<RoomRateOverride> findByRoomTypeIdAndRateDateBetween(
            Long roomTypeId,
            LocalDate startDate,
            LocalDate endDate
    );
}
