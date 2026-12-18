package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.refund.CreateRefundRequest;
import com.hotel.hotel_reservation_system.dto.request.refund.RefundDecisionRequest;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.refund.RefundResponse;
import com.hotel.hotel_reservation_system.service.RefundService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/refunds")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
@Tag(name = "Refunds", description = "Refund request submission and review workflow")
public class RefundController {

    private static final String ADMIN = "hasAnyRole('ADMIN','SUPER_ADMIN')";

    private final RefundService refundService;

    @Operation(summary = "Submit a refund request")
    @PostMapping
    public ResponseEntity<ApiResponse<RefundResponse>> submit(@Valid @RequestBody CreateRefundRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Refund request submitted", refundService.submit(request)));
    }

    @Operation(summary = "Get refund request detail")
    @GetMapping("/{refundId}")
    public ApiResponse<RefundResponse> getById(@PathVariable Long refundId) {
        return ApiResponse.success(refundService.getById(refundId));
    }

    @Operation(summary = "List refund request history")
    @GetMapping
    public ApiResponse<PageResponse<RefundResponse>> getHistory(
            @RequestParam(required = false) String bookingReference,
            @PageableDefault(size = 10) Pageable pageable
    ) {
        return ApiResponse.success(refundService.getHistory(bookingReference, pageable));
    }

    @Operation(summary = "Approve a pending refund request")
    @PostMapping("/{refundId}/approve")
    @PreAuthorize(ADMIN)
    public ApiResponse<RefundResponse> approve(
            @PathVariable Long refundId,
            @RequestBody(required = false) @Valid RefundDecisionRequest request
    ) {
        return ApiResponse.success("Refund approved", refundService.approve(refundId, decisionRequest(request)));
    }

    @Operation(summary = "Reject a pending refund request")
    @PostMapping("/{refundId}/reject")
    @PreAuthorize(ADMIN)
    public ApiResponse<RefundResponse> reject(
            @PathVariable Long refundId,
            @RequestBody(required = false) @Valid RefundDecisionRequest request
    ) {
        return ApiResponse.success("Refund rejected", refundService.reject(refundId, decisionRequest(request)));
    }

    @Operation(summary = "Process an approved refund request")
    @PostMapping("/{refundId}/process")
    @PreAuthorize(ADMIN)
    public ApiResponse<RefundResponse> process(
            @PathVariable Long refundId,
            @RequestBody(required = false) @Valid RefundDecisionRequest request
    ) {
        return ApiResponse.success("Refund processed", refundService.process(refundId, decisionRequest(request)));
    }

    private RefundDecisionRequest decisionRequest(RefundDecisionRequest request) {
        return request == null ? new RefundDecisionRequest() : request;
    }
}
