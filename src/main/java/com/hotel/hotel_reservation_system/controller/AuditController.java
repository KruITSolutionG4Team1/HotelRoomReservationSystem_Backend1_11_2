package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.response.audit.AuditLogResponse;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.service.AuditService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;

@RestController
@PreAuthorize("hasRole('SUPER_ADMIN')")
@RequestMapping("/api/v1/audits")
@RequiredArgsConstructor
@Tag(name = "Audit Logs", description = "Administrative audit trail retrieval for Super Admin")
public class AuditController {

    private final AuditService auditService;

    @Operation(summary = "List and filter audit logs", description = "Requires SUPER_ADMIN. Filter by actor, action, entity type, entity id and creation time range.")
    @GetMapping
    public ApiResponse<PageResponse<AuditLogResponse>> search(
            @Parameter(description = "Actor user id") @RequestParam(required = false) Long actorId,
            @Parameter(description = "Exact action, e.g. PAYMENT_RECORDED") @RequestParam(required = false) String action,
            @Parameter(description = "Entity type, e.g. Payment, Reservation, User") @RequestParam(required = false) String entityType,
            @Parameter(description = "Affected record id") @RequestParam(required = false) Long entityId,
            @Parameter(description = "Inclusive start of created-at range (ISO date-time)") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime from,
            @Parameter(description = "Exclusive end of created-at range (ISO date-time)") @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime to,
            @PageableDefault(size = 20) Pageable pageable) {
        return ApiResponse.success(auditService.search(actorId, action, entityType, entityId, from, to, pageable));
    }

    @Operation(summary = "Get a single audit log entry")
    @GetMapping("/{auditId}")
    public ApiResponse<AuditLogResponse> getById(@PathVariable Long auditId) {
        return ApiResponse.success(auditService.getById(auditId));
    }
}
