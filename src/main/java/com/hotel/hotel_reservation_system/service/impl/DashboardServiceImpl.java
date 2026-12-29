package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.response.dashboard.DashboardSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.dashboard.ReservationSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.dashboard.RoomSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.dashboard.StaffSummaryResponse;
import com.hotel.hotel_reservation_system.enums.CleaningTaskStatus;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.RoomStatus;
import com.hotel.hotel_reservation_system.enums.ServiceRequestStatus;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.repository.CleaningTaskRepository;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.RoomRepository;
import com.hotel.hotel_reservation_system.repository.ServiceRequestRepository;
import com.hotel.hotel_reservation_system.repository.StayRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private static final List<UserRole> STAFF_ROLES =
            List.of(UserRole.STAFF, UserRole.ADMIN, UserRole.SUPER_ADMIN);
    private static final List<ServiceRequestStatus> OPEN_REQUESTS =
            List.of(ServiceRequestStatus.REQUESTED, ServiceRequestStatus.ACKNOWLEDGED, ServiceRequestStatus.IN_PROGRESS);
    private static final List<CleaningTaskStatus> OPEN_TASKS =
            List.of(CleaningTaskStatus.PENDING, CleaningTaskStatus.ASSIGNED, CleaningTaskStatus.IN_PROGRESS);
    private static final List<ReservationStatus> ARRIVAL_STATUSES =
            List.of(ReservationStatus.PENDING, ReservationStatus.CONFIRMED, ReservationStatus.CHECKED_IN);
    private static final List<ReservationStatus> DEPARTURE_STATUSES =
            List.of(ReservationStatus.CHECKED_IN, ReservationStatus.CHECKED_OUT);

    private final RoomRepository roomRepository;
    private final ReservationRepository reservationRepository;
    private final StayRepository stayRepository;
    private final UserRepository userRepository;
    private final ServiceRequestRepository serviceRequestRepository;
    private final CleaningTaskRepository cleaningTaskRepository;

    @Override
    @Transactional(readOnly = true)
    public DashboardSummaryResponse getSummary() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        return DashboardSummaryResponse.builder()
                .date(today)
                .rooms(getRoomSummary())
                .staff(getStaffSummary())
                .reservations(getReservationSummary())
                .guestAccounts(userRepository.countByRoleAndActiveTrue(UserRole.CUSTOMER))
                .openServiceRequests(serviceRequestRepository.countByStatusIn(OPEN_REQUESTS))
                .openCleaningTasks(cleaningTaskRepository.countByStatusIn(OPEN_TASKS))
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public RoomSummaryResponse getRoomSummary() {
        long total = roomRepository.count();
        long active = roomRepository.countByActiveTrue();
        Map<RoomStatus, Long> byStatus = new EnumMap<>(RoomStatus.class);
        for (RoomStatus status : RoomStatus.values()) {
            byStatus.put(status, roomRepository.countByStatusAndActiveTrue(status));
        }
        return RoomSummaryResponse.builder()
                .total(total)
                .active(active)
                .inactive(total - active)
                .byStatus(byStatus)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public StaffSummaryResponse getStaffSummary() {
        long total = userRepository.countByRoleNot(UserRole.CUSTOMER);
        long active = userRepository.countByRoleInAndActiveTrue(STAFF_ROLES);
        Map<UserRole, Long> byRole = new EnumMap<>(UserRole.class);
        for (UserRole role : STAFF_ROLES) {
            byRole.put(role, userRepository.countByRoleAndActiveTrue(role));
        }
        Map<StaffDuty, Long> byDuty = new EnumMap<>(StaffDuty.class);
        for (StaffDuty duty : StaffDuty.values()) {
            byDuty.put(duty, userRepository.countByRoleAndStaffDutyAndActiveTrue(UserRole.STAFF, duty));
        }
        return StaffSummaryResponse.builder()
                .total(total)
                .active(active)
                .inactive(total - active)
                .byRole(byRole)
                .byDuty(byDuty)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public ReservationSummaryResponse getReservationSummary() {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Map<ReservationStatus, Long> byStatus = new EnumMap<>(ReservationStatus.class);
        for (ReservationStatus status : ReservationStatus.values()) {
            byStatus.put(status, reservationRepository.countByStatus(status));
        }
        return ReservationSummaryResponse.builder()
                .byStatus(byStatus)
                .todayArrivals(reservationRepository.countByCheckInDateAndStatusIn(today, ARRIVAL_STATUSES))
                .todayDepartures(reservationRepository.countByCheckOutDateAndStatusIn(today, DEPARTURE_STATUSES))
                .activeStays(stayRepository.countByActualCheckOutIsNull())
                .build();
    }
}
