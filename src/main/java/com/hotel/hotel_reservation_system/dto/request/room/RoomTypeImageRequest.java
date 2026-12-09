package com.hotel.hotel_reservation_system.dto.request.room;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class RoomTypeImageRequest {

    @NotBlank(message = "Image URL is required")
    @Size(max = 500, message = "Image URL must not exceed 500 characters")
    private String imageUrl;

    @Size(max = 255, message = "Caption must not exceed 255 characters")
    private String caption;

    @Min(value = 0, message = "Display order must be 0 or greater")
    private Integer displayOrder = 0;

    private Boolean primary = false;
}
