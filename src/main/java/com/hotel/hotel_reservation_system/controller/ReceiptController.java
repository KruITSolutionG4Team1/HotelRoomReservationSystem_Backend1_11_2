package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.ReceiptResponse;
import com.hotel.hotel_reservation_system.service.ReceiptService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/receipts")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
@Tag(name = "Receipts", description = "Receipt retrieval by unique receipt reference")
public class ReceiptController {

    private final ReceiptService receiptService;

    @Operation(summary = "Get a receipt by receipt number")
    @GetMapping("/{receiptNumber}")
    public ApiResponse<ReceiptResponse> getByReceiptNumber(@PathVariable String receiptNumber) {
        return ApiResponse.success(receiptService.getByReceiptNumber(receiptNumber));
    }

    @Operation(summary = "Download a receipt as PDF by receipt number")
    @GetMapping("/{receiptNumber}/pdf")
    public ResponseEntity<byte[]> getPdfByReceiptNumber(@PathVariable String receiptNumber) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\""
                        + receiptNumber.replaceAll("[^A-Za-z0-9._-]", "_") + ".pdf\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(receiptService.generatePdfByReceiptNumber(receiptNumber));
    }
}
