package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.enums.RoomStatus;
import com.hotel.hotel_reservation_system.model.Room;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RoomRepository extends JpaRepository<Room, Long>, JpaSpecificationExecutor<Room> {

    boolean existsByRoomNumberIgnoreCase(String roomNumber);

    boolean existsByRoomNumberIgnoreCaseAndIdNot(String roomNumber, Long id);

    long countByRoomTypeIdAndActiveTrue(Long roomTypeId);

    long countByRoomTypeIdAndActiveTrueAndStatus(Long roomTypeId, RoomStatus status);

    long countByActiveTrue();

    long countByStatusAndActiveTrue(RoomStatus status);

    @Query("""
            select rt.id as roomTypeId,
                   rt.name as roomTypeName,
                   rt.active as roomTypeActive,
                   count(r.id) as totalRooms,
                   sum(case when r.active = true then 1L else 0L end) as activeRooms,
                   sum(case when r.active = false then 1L else 0L end) as inactiveRooms,
                   sum(case when r.active = true and r.status = com.hotel.hotel_reservation_system.enums.RoomStatus.READY then 1L else 0L end) as readyRooms,
                   sum(case when r.active = true and r.status = com.hotel.hotel_reservation_system.enums.RoomStatus.OCCUPIED then 1L else 0L end) as occupiedRooms,
                   sum(case when r.active = true and r.status = com.hotel.hotel_reservation_system.enums.RoomStatus.DIRTY then 1L else 0L end) as dirtyRooms,
                   sum(case when r.active = true and r.status = com.hotel.hotel_reservation_system.enums.RoomStatus.CLEANING then 1L else 0L end) as cleaningRooms,
                   sum(case when r.active = true and r.status = com.hotel.hotel_reservation_system.enums.RoomStatus.MAINTENANCE then 1L else 0L end) as maintenanceRooms
            from RoomType rt
            left join Room r on r.roomType = rt
            where (:roomTypeId is null or rt.id = :roomTypeId)
            group by rt.id, rt.name, rt.active
            order by rt.name asc
            """)

    List<RoomInventoryProjection> findInventory(@Param("roomTypeId") Long roomTypeId);

    @Query("""
            select count(r)
            from Room r
            where r.roomType.id = :roomTypeId
              and r.active = true
              and r.status not in :blockedStatuses
            """)
    long countEligibleRooms(
            @Param("roomTypeId") Long roomTypeId,
            @Param("blockedStatuses") Collection<RoomStatus> blockedStatuses
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select r from Room r where r.id = :id")
    Optional<Room> findByIdForUpdate(@Param("id") Long id);

    @EntityGraph(attributePaths = {"roomType"})
    @Query("""
            select r from Room r
            where r.active = true
              and r.status = :status
              and (:roomTypeId is null or r.roomType.id = :roomTypeId)
              and (:roomNumber is null or lower(r.roomNumber) like lower(concat('%', cast(:roomNumber as string), '%')))
              and (:floorNumber is null or r.floorNumber = :floorNumber)
              and not exists (select s from Stay s where s.room = r and s.actualCheckOut is null)
            """)
    Page<Room> findAssignableRooms(
            @Param("status") RoomStatus status,
            @Param("roomTypeId") Long roomTypeId,
            @Param("roomNumber") String roomNumber,
            @Param("floorNumber") Integer floorNumber,
            Pageable pageable
    );

    @EntityGraph(attributePaths = {"roomType"})
    @Query("""
            select r from Room r
            where r.active = true
              and r.status = :status
              and (:roomTypeId is null or r.roomType.id = :roomTypeId)
              and not exists (select s from Stay s
                              where s.room = r and s.actualCheckOut is null
                                and s.reservation.checkInDate < :checkOutDate
                                and s.reservation.checkOutDate > :checkInDate)
            """)
    Page<Room> findAssignableRoomsForStay(
            @Param("status") RoomStatus status,
            @Param("roomTypeId") Long roomTypeId,
            @Param("checkInDate") java.time.LocalDate checkInDate,
            @Param("checkOutDate") java.time.LocalDate checkOutDate,
            Pageable pageable
    );
}
