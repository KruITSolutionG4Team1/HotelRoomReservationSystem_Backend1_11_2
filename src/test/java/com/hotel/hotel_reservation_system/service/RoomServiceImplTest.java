package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.response.room.RoomDetailResponse;
import com.hotel.hotel_reservation_system.enums.RoomStatus;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ForbiddenException;
import com.hotel.hotel_reservation_system.mapper.RoomMapper;
import com.hotel.hotel_reservation_system.model.Room;
import com.hotel.hotel_reservation_system.model.RoomStatusHistory;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.RoomRepository;
import com.hotel.hotel_reservation_system.repository.RoomStatusHistoryRepository;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CurrentUserProvider;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.service.impl.RoomServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoomServiceImplTest {

    @Mock
    private RoomRepository roomRepository;
    @Mock
    private RoomTypeRepository roomTypeRepository;
    @Mock
    private RoomStatusHistoryRepository roomStatusHistoryRepository;
    @Mock
    private RoomMapper roomMapper;
    @Mock
    private CurrentUserProvider currentUserProvider;
    @Mock
    private UserRepository userRepository;
    @Mock
    private com.hotel.hotel_reservation_system.repository.StayRepository stayRepository;
    @Mock
    private com.hotel.hotel_reservation_system.service.AuditService auditService;

    private RoomServiceImpl roomService;

    @BeforeEach
    void setUp() {
        roomService = new RoomServiceImpl(roomRepository, roomTypeRepository, roomStatusHistoryRepository,
                roomMapper, currentUserProvider, userRepository, stayRepository, auditService);
    }

    @Test
    void housekeepingCannotCheckIn() {
        when(currentUserProvider.requirePrincipal()).thenReturn(principal(UserRole.STAFF, StaffDuty.HOUSEKEEPING));

        assertThrows(ForbiddenException.class,
                () -> roomService.updateStatus(1L, RoomStatus.OCCUPIED, null));
    }

    @Test
    void frontDeskCannotMarkRoomReady() {
        when(currentUserProvider.requirePrincipal()).thenReturn(principal(UserRole.STAFF, StaffDuty.FRONT_DESK));

        assertThrows(ForbiddenException.class,
                () -> roomService.updateStatus(1L, RoomStatus.READY, null));
    }

    @Test
    void housekeepingMarksCleaningAndRecordsActor() {
        CustomUserDetails principal = principal(UserRole.STAFF, StaffDuty.HOUSEKEEPING);
        when(currentUserProvider.requirePrincipal()).thenReturn(principal);

        Room room = room(RoomStatus.DIRTY);
        when(roomRepository.findById(1L)).thenReturn(Optional.of(room));
        when(roomMapper.toRoomDetailResponse(room)).thenReturn(RoomDetailResponse.builder().build());

        User actor = new User();
        actor.setId(principal.getId());
        when(userRepository.getReferenceById(principal.getId())).thenReturn(actor);

        roomService.updateStatus(1L, RoomStatus.CLEANING, "Turn over");

        ArgumentCaptor<RoomStatusHistory> captor = ArgumentCaptor.forClass(RoomStatusHistory.class);
        verify(roomStatusHistoryRepository).save(captor.capture());
        RoomStatusHistory history = captor.getValue();

        assertEquals(RoomStatus.CLEANING, room.getStatus());
        assertEquals(RoomStatus.DIRTY, history.getPreviousStatus());
        assertEquals(RoomStatus.CLEANING, history.getNewStatus());
        assertSame(actor, history.getChangedBy());
        assertEquals("Turn over", history.getReason());
    }

    @Test
    void frontDeskChecksInReadyRoom() {
        CustomUserDetails principal = principal(UserRole.STAFF, StaffDuty.FRONT_DESK);
        when(currentUserProvider.requirePrincipal()).thenReturn(principal);

        Room room = room(RoomStatus.READY);
        when(roomRepository.findById(1L)).thenReturn(Optional.of(room));
        when(roomMapper.toRoomDetailResponse(room)).thenReturn(RoomDetailResponse.builder().build());
        when(userRepository.getReferenceById(principal.getId())).thenReturn(new User());

        roomService.updateStatus(1L, RoomStatus.OCCUPIED, null);

        assertEquals(RoomStatus.OCCUPIED, room.getStatus());
        verify(roomStatusHistoryRepository).save(any(RoomStatusHistory.class));
    }

    @Test
    void adminBypassesDutyRestriction() {
        CustomUserDetails principal = principal(UserRole.ADMIN, null);
        when(currentUserProvider.requirePrincipal()).thenReturn(principal);

        Room room = room(RoomStatus.OCCUPIED);
        when(roomRepository.findById(1L)).thenReturn(Optional.of(room));
        when(roomMapper.toRoomDetailResponse(room)).thenReturn(RoomDetailResponse.builder().build());
        when(userRepository.getReferenceById(principal.getId())).thenReturn(new User());

        roomService.updateStatus(1L, RoomStatus.MAINTENANCE, "Repair");

        assertEquals(RoomStatus.MAINTENANCE, room.getStatus());
    }

    @Test
    void dirtyRoomCannotBeMarkedReadyDirectly() {
        when(currentUserProvider.requirePrincipal()).thenReturn(principal(UserRole.STAFF, StaffDuty.HOUSEKEEPING));

        Room room = room(RoomStatus.DIRTY);
        when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

        assertThrows(ConflictException.class,
                () -> roomService.updateStatus(1L, RoomStatus.READY, null));
        assertEquals(RoomStatus.DIRTY, room.getStatus());
    }

    @Test
    void staffCannotReleaseRoomFromMaintenance() {
        when(currentUserProvider.requirePrincipal()).thenReturn(principal(UserRole.STAFF, StaffDuty.HOUSEKEEPING));

        Room room = room(RoomStatus.MAINTENANCE);
        when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

        assertThrows(ForbiddenException.class,
                () -> roomService.updateStatus(1L, RoomStatus.READY, null));
        assertEquals(RoomStatus.MAINTENANCE, room.getStatus());
        verify(roomStatusHistoryRepository, never()).save(any());
    }

    @Test
    void adminCanReleaseRoomFromMaintenance() {
        when(currentUserProvider.requirePrincipal()).thenReturn(principal(UserRole.ADMIN, null));

        Room room = room(RoomStatus.MAINTENANCE);
        when(roomRepository.findById(1L)).thenReturn(Optional.of(room));
        when(roomMapper.toRoomDetailResponse(room)).thenReturn(RoomDetailResponse.builder().build());
        when(userRepository.getReferenceById(any())).thenReturn(new User());

        roomService.updateStatus(1L, RoomStatus.READY, "Maintenance done");

        assertEquals(RoomStatus.READY, room.getStatus());
        verify(roomStatusHistoryRepository).save(any(RoomStatusHistory.class));
    }

    @Test
    void roomWithActiveStayCannotChangeStatusManually() {
        when(currentUserProvider.requirePrincipal()).thenReturn(principal(UserRole.ADMIN, null));

        Room room = room(RoomStatus.OCCUPIED);
        when(roomRepository.findById(1L)).thenReturn(Optional.of(room));
        when(stayRepository.existsInHouseGuest(1L)).thenReturn(true);

        assertThrows(ConflictException.class,
                () -> roomService.updateStatus(1L, RoomStatus.CLEANING, "Stayover clean"));
        assertEquals(RoomStatus.OCCUPIED, room.getStatus());
        verify(roomStatusHistoryRepository, never()).save(any());
    }

    @Test
    void cannotChangeStatusOfInactiveRoom() {
        when(currentUserProvider.requirePrincipal()).thenReturn(principal(UserRole.ADMIN, null));

        Room room = room(RoomStatus.READY);
        room.setActive(false);
        when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

        assertThrows(ConflictException.class,
                () -> roomService.updateStatus(1L, RoomStatus.OCCUPIED, null));
    }

    @Test
    void cannotDeactivateOccupiedRoom() {
        Room room = room(RoomStatus.OCCUPIED);
        when(roomRepository.findById(1L)).thenReturn(Optional.of(room));

        assertThrows(ConflictException.class, () -> roomService.updateActive(1L, false));
    }

    @Test
    void canDeactivateReadyRoom() {
        Room room = room(RoomStatus.READY);
        when(roomRepository.findById(1L)).thenReturn(Optional.of(room));
        when(roomMapper.toRoomDetailResponse(room)).thenReturn(RoomDetailResponse.builder().build());

        roomService.updateActive(1L, false);

        assertFalse(room.isActive());
    }

    private Room room(RoomStatus status) {
        Room room = new Room();
        room.setId(1L);
        room.setRoomNumber("101");
        room.setStatus(status);
        room.setActive(true);
        return room;
    }

    private CustomUserDetails principal(UserRole role, StaffDuty duty) {
        User user = new User();
        user.setId(7L);
        user.setEmail("user@example.com");
        user.setPasswordHash("pw");
        user.setRole(role);
        user.setStaffDuty(duty);
        user.setActive(true);
        user.setEmailVerified(true);
        return new CustomUserDetails(user);
    }
}
