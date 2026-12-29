package com.hotel.hotel_reservation_system.repository;

import com.hotel.hotel_reservation_system.enums.CleaningTaskStatus;
import com.hotel.hotel_reservation_system.model.CleaningTask;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface CleaningTaskRepository
        extends JpaRepository<CleaningTask, Long>, JpaSpecificationExecutor<CleaningTask> {

    long countByStatusIn(java.util.Collection<com.hotel.hotel_reservation_system.enums.CleaningTaskStatus> statuses);

    Optional<CleaningTask> findFirstByRoomIdAndStatusInOrderByIdDesc(
            Long roomId,
            Collection<CleaningTaskStatus> statuses
    );

    boolean existsByRoomIdAndStatusIn(Long roomId, Collection<CleaningTaskStatus> statuses);

    @Query("""
            SELECT t FROM CleaningTask t
            WHERE t.room.id IN :roomIds AND t.status IN :statuses
            """)
    List<CleaningTask> findOpenTasksByRoomIds(
            @Param("roomIds") List<Long> roomIds,
            @Param("statuses") Collection<CleaningTaskStatus> statuses
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM CleaningTask t WHERE t.id = :id")
    Optional<CleaningTask> findByIdForUpdate(@Param("id") Long id);
}
