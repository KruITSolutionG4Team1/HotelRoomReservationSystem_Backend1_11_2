package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.dto.response.payment.ReceiptResponse;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ResourceNotFoundException;
import com.hotel.hotel_reservation_system.mapper.PaymentMapper;
import com.hotel.hotel_reservation_system.model.Hotel;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.repository.HotelRepository;
import com.hotel.hotel_reservation_system.repository.PaymentRepository;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import com.hotel.hotel_reservation_system.service.PaymentAccessService;
import com.hotel.hotel_reservation_system.service.ReceiptPdfGenerator;
import com.hotel.hotel_reservation_system.service.ReceiptService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ReceiptServiceImpl implements ReceiptService {

    private final PaymentRepository paymentRepository;
    private final HotelRepository hotelRepository;
    private final PaymentAccessService access;
    private final PaymentMapper paymentMapper;
    private final ReceiptPdfGenerator pdfGenerator;

    @Override
    public ReceiptResponse getByPaymentId(Long paymentId) {
        Payment payment = paymentRepository.findById(paymentId)
                .orElseThrow(() -> new ResourceNotFoundException("Payment not found"));
        requireCanView(payment);
        return toReceipt(payment);
    }

    @Override
    public ReceiptResponse getByReceiptNumber(String receiptNumber) {
        Payment payment = paymentRepository.findByReceiptNumber(receiptNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Receipt not found"));
        requireCanView(payment);
        return toReceipt(payment);
    }

    @Override
    public byte[] generatePdfByPaymentId(Long paymentId) {
        return pdfGenerator.generate(getByPaymentId(paymentId));
    }

    @Override
    public byte[] generatePdfByReceiptNumber(String receiptNumber) {
        return pdfGenerator.generate(getByReceiptNumber(receiptNumber));
    }

    private void requireCanView(Payment payment) {
        CustomUserDetails principal = access.requirePrincipal();
        access.requireCanView(payment.getReservation(), principal);
        if (!payment.getPaymentStatus().isCollected() || payment.getReceiptNumber() == null) {
            throw new BadRequestException("Receipt is available only after a successful payment");
        }
    }

    private ReceiptResponse toReceipt(Payment payment) {
        Hotel hotel = hotelRepository.findFirstBySingletonKeyOrderByIdAsc(1).orElse(null);
        return paymentMapper.toReceiptResponse(payment, hotel);
    }
}
