package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.response.dashboard.RoomSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.dashboard.StaffSummaryResponse;
import com.hotel.hotel_reservation_system.dto.response.report.AmountSummary;
import com.hotel.hotel_reservation_system.dto.response.report.InventoryReportResponse;
import com.hotel.hotel_reservation_system.dto.response.report.OccupancyReportResponse;
import com.hotel.hotel_reservation_system.dto.response.report.PaymentReportResponse;
import com.hotel.hotel_reservation_system.dto.response.report.RefundReportResponse;
import com.hotel.hotel_reservation_system.dto.response.report.ReservationReportResponse;
import com.hotel.hotel_reservation_system.dto.response.report.RevenueReportResponse;
import com.hotel.hotel_reservation_system.enums.PaymentMethod;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.enums.RefundStatus;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.model.Refund;
import com.hotel.hotel_reservation_system.repository.PaymentRepository;
import com.hotel.hotel_reservation_system.repository.RefundRepository;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.RoomInventoryProjection;
import com.hotel.hotel_reservation_system.repository.RoomRepository;
import com.hotel.hotel_reservation_system.service.DashboardService;
import com.hotel.hotel_reservation_system.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReportServiceImpl implements ReportService {

    private static final Set<PaymentStatus> COLLECTED_STATUSES = Set.of(
            PaymentStatus.SUCCESSFUL,
            PaymentStatus.PARTIALLY_REFUNDED,
            PaymentStatus.REFUNDED
    );

    private final PaymentRepository paymentRepository;
    private final RefundRepository refundRepository;
    private final ReservationRepository reservationRepository;
    private final RoomRepository roomRepository;
    private final DashboardService dashboardService;

    @Override
    public RevenueReportResponse getRevenue(LocalDateTime from, LocalDateTime to) {
        List<Payment> collected = paymentRepository.findAll(collectedInPeriod(from, to));
        BigDecimal gross = BigDecimal.ZERO;
        Map<PaymentMethod, AmountSummary> byMethod = new EnumMap<>(PaymentMethod.class);
        for (Payment payment : collected) {
            gross = gross.add(payment.getAmount());
            accumulate(byMethod, payment.getPaymentMethod(), payment.getAmount());
        }

        List<Refund> processed = refundRepository.findAll(processedInPeriod(from, to));
        BigDecimal refundTotal = BigDecimal.ZERO;
        for (Refund refund : processed) {
            refundTotal = refundTotal.add(refund.getAmount());
        }

        return RevenueReportResponse.builder()
                .from(from)
                .to(to)
                .grossCollected(gross)
                .processedRefunds(refundTotal)
                .netRevenue(gross.subtract(refundTotal))
                .paymentCount(collected.size())
                .refundCount(processed.size())
                .byMethod(byMethod)
                .build();
    }

    @Override
    public PaymentReportResponse getPayments(LocalDateTime from, LocalDateTime to) {
        List<Payment> rows = paymentRepository.findAll(createdInPeriod(from, to));
        Map<PaymentStatus, AmountSummary> byStatus = new EnumMap<>(PaymentStatus.class);
        Map<PaymentMethod, AmountSummary> byMethod = new EnumMap<>(PaymentMethod.class);
        for (PaymentStatus status : PaymentStatus.values()) {
            byStatus.put(status, new AmountSummary(0, BigDecimal.ZERO));
        }
        for (PaymentMethod method : PaymentMethod.values()) {
            byMethod.put(method, new AmountSummary(0, BigDecimal.ZERO));
        }
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (Payment payment : rows) {
            totalAmount = totalAmount.add(payment.getAmount());
            accumulate(byStatus, payment.getPaymentStatus(), payment.getAmount());
            accumulate(byMethod, payment.getPaymentMethod(), payment.getAmount());
        }
        return PaymentReportResponse.builder()
                .from(from)
                .to(to)
                .total(rows.size())
                .totalAmount(totalAmount)
                .byStatus(byStatus)
                .byMethod(byMethod)
                .build();
    }

    @Override
    public RefundReportResponse getRefunds(LocalDateTime from, LocalDateTime to) {
        List<Refund> rows = refundRepository.findAll(createdInPeriod(from, to));
        Map<RefundStatus, AmountSummary> byStatus = new EnumMap<>(RefundStatus.class);
        for (RefundStatus status : RefundStatus.values()) {
            byStatus.put(status, new AmountSummary(0, BigDecimal.ZERO));
        }
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (Refund refund : rows) {
            totalAmount = totalAmount.add(refund.getAmount());
            accumulate(byStatus, refund.getRefundStatus(), refund.getAmount());
        }
        return RefundReportResponse.builder()
                .from(from)
                .to(to)
                .total(rows.size())
                .totalAmount(totalAmount)
                .byStatus(byStatus)
                .build();
    }

    @Override
    public ReservationReportResponse getReservations(LocalDateTime from, LocalDateTime to) {
        List<com.hotel.hotel_reservation_system.model.Reservation> rows =
                reservationRepository.findAll(createdInPeriod(from, to));
        Map<ReservationStatus, Long> byStatus = new EnumMap<>(ReservationStatus.class);
        for (ReservationStatus status : ReservationStatus.values()) {
            byStatus.put(status, 0L);
        }
        for (com.hotel.hotel_reservation_system.model.Reservation reservation : rows) {
            byStatus.merge(reservation.getStatus(), 1L, Long::sum);
        }
        return ReservationReportResponse.builder()
                .from(from)
                .to(to)
                .total(rows.size())
                .byStatus(byStatus)
                .build();
    }

    @Override
    public InventoryReportResponse getInventory() {
        RoomSummaryResponse rooms = dashboardService.getRoomSummary();
        List<InventoryReportResponse.RoomTypeInventoryRow> rows = roomRepository.findInventory(null).stream()
                .map(this::toInventoryRow)
                .toList();
        return InventoryReportResponse.builder()
                .total(rooms.getTotal())
                .active(rooms.getActive())
                .inactive(rooms.getInactive())
                .byStatus(rooms.getByStatus())
                .byRoomType(rows)
                .build();
    }

    @Override
    public OccupancyReportResponse getOccupancy() {
        List<RoomInventoryProjection> projections = roomRepository.findInventory(null);
        long total = 0;
        long active = 0;
        long occupied = 0;
        List<OccupancyReportResponse.RoomTypeOccupancyRow> rows = new ArrayList<>();
        for (RoomInventoryProjection projection : projections) {
            long typeTotal = projection.getTotalRooms() != null ? projection.getTotalRooms() : 0;
            long typeActive = projection.getActiveRooms() != null ? projection.getActiveRooms() : 0;
            long typeOccupied = projection.getOccupiedRooms() != null ? projection.getOccupiedRooms() : 0;
            total += typeTotal;
            active += typeActive;
            occupied += typeOccupied;
            rows.add(OccupancyReportResponse.RoomTypeOccupancyRow.builder()
                    .roomTypeName(projection.getRoomTypeName())
                    .total(typeTotal)
                    .occupied(typeOccupied)
                    .occupancyRate(rate(typeOccupied, typeActive))
                    .build());
        }
        return OccupancyReportResponse.builder()
                .totalRooms(total)
                .activeRooms(active)
                .occupiedRooms(occupied)
                .occupancyRate(rate(occupied, active))
                .byRoomType(rows)
                .build();
    }

    @Override
    public StaffSummaryResponse getStaff() {
        return dashboardService.getStaffSummary();
    }

    private InventoryReportResponse.RoomTypeInventoryRow toInventoryRow(RoomInventoryProjection projection) {
        long total = projection.getTotalRooms() != null ? projection.getTotalRooms() : 0;
        long active = projection.getActiveRooms() != null ? projection.getActiveRooms() : 0;
        long inactive = projection.getInactiveRooms() != null ? projection.getInactiveRooms() : 0;
        long occupied = projection.getOccupiedRooms() != null ? projection.getOccupiedRooms() : 0;
        return InventoryReportResponse.RoomTypeInventoryRow.builder()
                .roomTypeName(projection.getRoomTypeName())
                .total(total)
                .active(active)
                .inactive(inactive)
                .occupied(occupied)
                .build();
    }

    private Specification<Payment> collectedInPeriod(LocalDateTime from, LocalDateTime to) {
        return (root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            predicates.add(root.get("paymentStatus").in(COLLECTED_STATUSES));
            predicates.add(cb.isNotNull(root.get("paidAt")));
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("paidAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThan(root.get("paidAt"), to));
            }
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
    }

    private Specification<Refund> processedInPeriod(LocalDateTime from, LocalDateTime to) {
        return (root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            predicates.add(cb.equal(root.get("refundStatus"), RefundStatus.PROCESSED));
            predicates.add(cb.isNotNull(root.get("completedAt")));
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("completedAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThan(root.get("completedAt"), to));
            }
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
    }

    private <T> Specification<T> createdInPeriod(LocalDateTime from, LocalDateTime to) {
        return (root, query, cb) -> {
            List<jakarta.persistence.criteria.Predicate> predicates = new ArrayList<>();
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("createdAt"), from));
            }
            if (to != null) {
                predicates.add(cb.lessThan(root.get("createdAt"), to));
            }
            return cb.and(predicates.toArray(new jakarta.persistence.criteria.Predicate[0]));
        };
    }

    private <K> void accumulate(Map<K, AmountSummary> map, K key, BigDecimal amount) {
        AmountSummary current = map.getOrDefault(key, new AmountSummary(0, BigDecimal.ZERO));
        map.put(key, new AmountSummary(current.getCount() + 1, current.getAmount().add(amount)));
    }

    private BigDecimal rate(long numerator, long denominator) {
        if (denominator == 0) {
            return BigDecimal.ZERO;
        }
        return BigDecimal.valueOf(numerator * 100.0 / denominator).setScale(1, RoundingMode.HALF_UP);
    }
}
