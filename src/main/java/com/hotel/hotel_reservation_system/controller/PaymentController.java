package com.hotel.hotel_reservation_system.controller;

import com.hotel.hotel_reservation_system.dto.request.payment.CreatePaymentIntentRequest;
import com.hotel.hotel_reservation_system.dto.request.payment.CreatePaymentRequest;
import com.hotel.hotel_reservation_system.dto.request.payment.SettlementRequest;
import com.hotel.hotel_reservation_system.dto.request.payment.UpdatePaymentStatusRequest;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.NLBankCheckoutResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.PaymentIntentResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.PaymentResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.ReceiptResponse;
import com.hotel.hotel_reservation_system.dto.response.payment.ReservationBalanceResponse;
import com.hotel.hotel_reservation_system.service.PaymentService;
import com.hotel.hotel_reservation_system.service.ReceiptService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Pageable;
import org.springframework.data.web.PageableDefault;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/payments")
@RequiredArgsConstructor
@PreAuthorize("isAuthenticated()")
@Tag(name = "Payments", description = "Payment recording, simulated payments, receipts and balances")
public class PaymentController {

    private static final String OPERATIONAL_STAFF =
            "hasAnyRole('ADMIN','SUPER_ADMIN') or (hasRole('STAFF') and hasAuthority('DUTY_FRONT_DESK'))";

    private final PaymentService paymentService;
    private final ReceiptService receiptService;

    @Operation(summary = "Record a cash or bank transfer payment")
    @PostMapping
    @PreAuthorize(OPERATIONAL_STAFF)
    public ResponseEntity<ApiResponse<PaymentResponse>> record(@Valid @RequestBody CreatePaymentRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Payment recorded", paymentService.recordPayment(request)));
    }

    @Operation(summary = "Initiate a simulated online payment intent")
    @PostMapping("/simulated/initiate")
    public ResponseEntity<ApiResponse<PaymentIntentResponse>> initiateSimulated(
            @Valid @RequestBody CreatePaymentIntentRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(
                        "Simulated payment intent created",
                        paymentService.initiateSimulatedPayment(request)
                ));
    }

    @Operation(summary = "Settle a simulated online payment using a backend-decided result")
    @PostMapping("/simulated/{paymentId}/settle")
    public ApiResponse<PaymentResponse> settleSimulated(
            @PathVariable Long paymentId,
            @Valid @RequestBody SettlementRequest request
    ) {
        return ApiResponse.success("Simulated payment settled", paymentService.settleSimulatedPayment(paymentId, request));
    }

    @Operation(summary = "Initiate an NL Bank sandbox payment (hosted checkout URL)")
    @PostMapping("/nlbank/initiate")
    @ResponseStatus(HttpStatus.CREATED)
    public ResponseEntity<ApiResponse<NLBankCheckoutResponse>> initiateNLBank(
            @Valid @RequestBody CreatePaymentIntentRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success(
                        "NL Bank checkout created",
                        paymentService.initiateNLBankPayment(request)
                ));
    }

    @Operation(summary = "Verify an NL Bank payment with the bank; marks paid only on a verified succeeded status")
    @PostMapping("/nlbank/{paymentId}/verify")
    public ApiResponse<PaymentResponse> verifyNLBank(@PathVariable Long paymentId) {
        return ApiResponse.success("NL Bank payment verified", paymentService.verifyNLBankPayment(paymentId));
    }

    @Operation(summary = "Update a payment through an authorized status workflow")
    @PostMapping("/{paymentId}/status")
    @PreAuthorize(OPERATIONAL_STAFF)
    public ApiResponse<PaymentResponse> updateStatus(
            @PathVariable Long paymentId,
            @Valid @RequestBody UpdatePaymentStatusRequest request
    ) {
        return ApiResponse.success("Payment status updated", paymentService.updateStatus(paymentId, request));
    }

    @Operation(summary = "Get payment detail")
    @GetMapping("/{paymentId}")
    public ApiResponse<PaymentResponse> getById(@PathVariable Long paymentId) {
        return ApiResponse.success(paymentService.getById(paymentId));
    }

    @Operation(summary = "Get receipt for a payment")
    @GetMapping("/{paymentId}/receipt")
    public ApiResponse<ReceiptResponse> getReceipt(@PathVariable Long paymentId) {
        return ApiResponse.success(receiptService.getByPaymentId(paymentId));
    }

    @Operation(summary = "Download a receipt as PDF")
    @GetMapping("/{paymentId}/receipt/pdf")
    public ResponseEntity<byte[]> getReceiptPdf(@PathVariable Long paymentId) {
        return pdfResponse(receiptService.generatePdfByPaymentId(paymentId), "payment-" + paymentId);
    }

    @Operation(summary = "List payments for a reservation")
    @GetMapping("/reservations/{bookingReference}")
    public ApiResponse<List<PaymentResponse>> getByReservation(@PathVariable String bookingReference) {
        return ApiResponse.success(paymentService.getByReservation(bookingReference));
    }

    @Operation(summary = "Get the outstanding balance of a reservation")
    @GetMapping("/reservations/{bookingReference}/balance")
    public ApiResponse<ReservationBalanceResponse> getBalance(@PathVariable String bookingReference) {
        return ApiResponse.success(paymentService.getBalance(bookingReference));
    }

    @Operation(summary = "List payment history")
    @GetMapping
    public ApiResponse<PageResponse<PaymentResponse>> getHistory(
            @RequestParam(required = false) String bookingReference,
            @PageableDefault(size = 10) Pageable pageable
    ) {
        return ApiResponse.success(paymentService.getHistory(bookingReference, pageable));
    }

    private ResponseEntity<byte[]> pdfResponse(byte[] content, String name) {
        return ResponseEntity.ok()
                .contentType(MediaType.APPLICATION_PDF)
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + name.replaceAll("[^A-Za-z0-9._-]", "_") + ".pdf\"")
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .body(content);
    }
}
