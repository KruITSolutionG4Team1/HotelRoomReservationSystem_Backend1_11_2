package com.hotel.hotel_reservation_system.dto.response.housekeeping;

import com.hotel.hotel_reservation_system.enums.CleaningTaskStatus;
import com.hotel.hotel_reservation_system.enums.RoomStatus;
import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class RoomToCleanResponse {

    private Long roomId;
    private String roomNumber;
    private Long roomTypeId;
    private String roomTypeName;
    private RoomStatus roomStatus;
    private Long openTaskId;
    private CleaningTaskStatus openTaskStatus;
    private Long assignedToUserId;
    private String assignedToName;
}
