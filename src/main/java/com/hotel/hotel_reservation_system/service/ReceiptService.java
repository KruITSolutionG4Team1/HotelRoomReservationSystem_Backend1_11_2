package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.response.payment.ReceiptResponse;

public interface ReceiptService {

    ReceiptResponse getByPaymentId(Long paymentId);

    ReceiptResponse getByReceiptNumber(String receiptNumber);

    byte[] generatePdfByPaymentId(Long paymentId);

    byte[] generatePdfByReceiptNumber(String receiptNumber);
}
