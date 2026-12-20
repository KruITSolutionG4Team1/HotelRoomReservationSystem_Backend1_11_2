package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.response.room.AvailableRoomResponse;
import com.hotel.hotel_reservation_system.enums.RoomStatus;
import com.hotel.hotel_reservation_system.enums.RoomTypeCategory;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.model.Room;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.repository.RoomRepository;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties =
        "spring.datasource.url=jdbc:h2:mem:room_inventory;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE")
class RoomInventoryIntegrationTest {

    @Autowired
    private RoomService roomService;
    @Autowired
    private RoomTypeService roomTypeService;
    @Autowired
    private RoomTypeRepository roomTypeRepository;
    @Autowired
    private RoomRepository roomRepository;

    @Test
    void totalsStayCorrectWhenFilteringByStatusAndInactiveRoomsAreNotBookable() {
        RoomType deluxe = createType("IT Deluxe", RoomTypeCategory.DELUXE);
        addRooms(deluxe, 4, RoomStatus.READY, true);
        addRooms(deluxe, 3, RoomStatus.OCCUPIED, true);
        addRooms(deluxe, 2, RoomStatus.CLEANING, true);
        addRooms(deluxe, 1, RoomStatus.READY, false);

        List<AvailableRoomResponse> inventory = roomService.getInventory(deluxe.getId(), null);
        assertEquals(1, inventory.size());
        AvailableRoomResponse summary = inventory.get(0);
        assertEquals(10, summary.getTotalRooms());
        assertEquals(9, summary.getActiveRooms());
        assertEquals(1, summary.getInactiveRooms());
        assertEquals(9, summary.getBookableRooms());
        assertEquals(4, summary.getReadyRooms());
        assertEquals(3, summary.getOccupiedRooms());
        assertEquals(2, summary.getCleaningRooms());
        assertEquals(0, summary.getDirtyRooms());

        List<AvailableRoomResponse> readyOnly = roomService.getInventory(deluxe.getId(), RoomStatus.READY);
        assertEquals(1, readyOnly.size());
        assertEquals(10, readyOnly.get(0).getTotalRooms());
        assertEquals(4, readyOnly.get(0).getReadyRooms());
        assertEquals(9, readyOnly.get(0).getBookableRooms());
    }

    @Test
    void statusFilterExcludesRoomTypesWithoutMatchingStatus() {
        RoomType suite = createType("IT Suite", RoomTypeCategory.SUITE);
        addRooms(suite, 2, RoomStatus.OCCUPIED, true);

        assertTrue(roomService.getInventory(suite.getId(), RoomStatus.READY).isEmpty());
        assertEquals(1, roomService.getInventory(suite.getId(), RoomStatus.OCCUPIED).size());
    }

    @Test
    void inactiveRoomTypesAreExcludedFromSummaryAndNotBookable() {
        RoomType inactive = createType("IT Inactive", RoomTypeCategory.STANDARD);
        addRooms(inactive, 2, RoomStatus.READY, true);
        inactive.setActive(false);
        roomTypeRepository.save(inactive);

        boolean present = roomService.getInventory(null, null).stream()
                .anyMatch(response -> response.getRoomTypeId().equals(inactive.getId()));
        assertFalse(present);

        List<AvailableRoomResponse> detail = roomService.getInventory(inactive.getId(), null);
        assertEquals(1, detail.size());
        assertEquals(0, detail.get(0).getBookableRooms());
        assertEquals(2, detail.get(0).getReadyRooms());
    }

    @Test
    void cannotDeactivateRoomTypeWhileItHasActiveRooms() {
        RoomType type = createType("IT Guard", RoomTypeCategory.STANDARD);
        Room room = addRooms(type, 1, RoomStatus.READY, true).get(0);

        assertThrows(ConflictException.class, () -> roomTypeService.updateActive(type.getId(), false));

        room.setActive(false);
        roomRepository.save(room);
        roomTypeService.updateActive(type.getId(), false);

        assertFalse(roomTypeRepository.findById(type.getId()).orElseThrow().isActive());
    }

    private RoomType createType(String name, RoomTypeCategory category) {
        RoomType type = new RoomType();
        type.setName(name);
        type.setCategory(category);
        type.setBasePrice(new BigDecimal("150.00"));
        type.setMaxOccupancy(2);
        type.setActive(true);
        return roomTypeRepository.save(type);
    }

    private List<Room> addRooms(RoomType type, int count, RoomStatus status, boolean active) {
        List<Room> rooms = new java.util.ArrayList<>();
        for (int i = 0; i < count; i++) {
            Room room = new Room();
            room.setRoomType(type);
            room.setRoomNumber(type.getName() + "-" + status + "-" + active + "-" + i);
            room.setStatus(status);
            room.setActive(active);
            rooms.add(roomRepository.save(room));
        }
        return rooms;
    }
}
