package com.hotel.hotel_reservation_system.dto.response.room;

import com.hotel.hotel_reservation_system.enums.RoomStatus;
import java.time.LocalDateTime;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RoomStatusHistoryResponse {
    private Long id;
    private Long roomId;
    private RoomStatus previousStatus;
    private RoomStatus newStatus;
    private Long changedById;
    private String changedByName;
    private String reason;
    private LocalDateTime createdAt;
}
