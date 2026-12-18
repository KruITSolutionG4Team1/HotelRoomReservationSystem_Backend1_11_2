package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.refund.CreateRefundRequest;
import com.hotel.hotel_reservation_system.dto.request.refund.RefundDecisionRequest;
import com.hotel.hotel_reservation_system.dto.response.common.PageResponse;
import com.hotel.hotel_reservation_system.dto.response.refund.RefundResponse;
import org.springframework.data.domain.Pageable;

public interface RefundService {

    RefundResponse submit(CreateRefundRequest request);

    RefundResponse getById(Long refundId);

    PageResponse<RefundResponse> getHistory(String bookingReference, Pageable pageable);

    RefundResponse approve(Long refundId, RefundDecisionRequest request);

    RefundResponse reject(Long refundId, RefundDecisionRequest request);

    RefundResponse process(Long refundId, RefundDecisionRequest request);
}
