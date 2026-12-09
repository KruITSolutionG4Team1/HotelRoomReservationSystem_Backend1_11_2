package com.hotel.hotel_reservation_system.dto.request.room;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class CreateRoomRequest {

    @NotNull(message = "Room type ID is required")
    private Long roomTypeId;

    @NotBlank(message = "Room number is required")
    @Size(max = 30, message = "Room number must not exceed 30 characters")
    private String roomNumber;

    @Min(value = 0, message = "Floor number must be 0 or greater")
    private Integer floorNumber;

    private String notes;

    private Boolean active = true;
}
