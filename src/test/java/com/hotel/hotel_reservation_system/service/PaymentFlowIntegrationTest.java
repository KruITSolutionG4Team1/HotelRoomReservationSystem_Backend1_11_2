package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.dto.request.payment.CreatePaymentIntentRequest;
import com.hotel.hotel_reservation_system.dto.request.payment.CreatePaymentRequest;
import com.hotel.hotel_reservation_system.dto.request.payment.SettlementRequest;
import com.hotel.hotel_reservation_system.dto.request.refund.CreateRefundRequest;
import com.hotel.hotel_reservation_system.dto.request.refund.RefundDecisionRequest;
import com.hotel.hotel_reservation_system.dto.response.payment.PaymentIntentResponse;
import com.hotel.hotel_reservation_system.enums.PaymentMethod;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.enums.PaymentType;
import com.hotel.hotel_reservation_system.enums.RefundStatus;
import com.hotel.hotel_reservation_system.enums.ReservationSource;
import com.hotel.hotel_reservation_system.enums.ReservationStatus;
import com.hotel.hotel_reservation_system.enums.RoomTypeCategory;
import com.hotel.hotel_reservation_system.enums.StaffDuty;
import com.hotel.hotel_reservation_system.enums.UserRole;
import com.hotel.hotel_reservation_system.exception.ForbiddenException;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.model.Reservation;
import com.hotel.hotel_reservation_system.model.RoomType;
import com.hotel.hotel_reservation_system.model.User;
import com.hotel.hotel_reservation_system.repository.PaymentRepository;
import com.hotel.hotel_reservation_system.repository.ReservationRepository;
import com.hotel.hotel_reservation_system.repository.RoomTypeRepository;
import com.hotel.hotel_reservation_system.repository.UserRepository;
import com.hotel.hotel_reservation_system.security.CustomUserDetails;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:payment_flow;MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE",
        "app.payment.simulation-mode=APPROVE",
        "app.payment.simulation-delay-ms=0"
})
class PaymentFlowIntegrationTest {

    @Autowired
    private PaymentService paymentService;
    @Autowired
    private RefundService refundService;
    @Autowired
    private ReceiptService receiptService;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoomTypeRepository roomTypeRepository;
    @Autowired
    private ReservationRepository reservationRepository;
    @Autowired
    private PaymentRepository paymentRepository;

    @MockitoBean
    private NotificationService notificationService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void paymentReceiptAndRefundFlowRespectsOwnershipAndBalances() {
        User customer = user("customer", UserRole.CUSTOMER, null);
        User otherCustomer = user("other", UserRole.CUSTOMER, null);
        User staff = user("staff", UserRole.STAFF, StaffDuty.FRONT_DESK);
        User admin = user("admin", UserRole.ADMIN, null);
        Reservation reservation = reservation(customer, roomType(), new BigDecimal("200.00"));
        String bookingReference = reservation.getBookingReference();

        authenticate(staff);
        var cash = paymentService.recordPayment(recordRequest(
                bookingReference, "100.00", PaymentMethod.CASH, UUID.randomUUID().toString()
        ));
        assertThat(cash.getPaymentStatus()).isEqualTo(PaymentStatus.SUCCESSFUL);
        assertThat(cash.getReceiptNumber()).isNotBlank();
        assertThat(paymentService.getBalance(bookingReference).getOutstandingBalance())
                .isEqualByComparingTo("100.00");

        authenticate(customer);
        var receipt = receiptService.getByPaymentId(cash.getId());
        assertThat(receipt.getReceiptNumber()).isEqualTo(cash.getReceiptNumber());
        assertThat(receiptService.generatePdfByPaymentId(cash.getId())).startsWith("%PDF-".getBytes());

        PaymentIntentResponse intent = paymentService.initiateSimulatedPayment(
                intentRequest(bookingReference, "100.00", UUID.randomUUID().toString())
        );
        SettlementRequest settlement = new SettlementRequest();
        settlement.setSimulationReference(intent.getSimulationReference());
        var settled = paymentService.settleSimulatedPayment(intent.getPaymentId(), settlement);
        assertThat(settled.getPaymentStatus()).isEqualTo(PaymentStatus.SUCCESSFUL);
        assertThat(settled.isSimulated()).isTrue();
        assertThat(paymentService.getBalance(bookingReference).isFullyPaid()).isTrue();

        authenticate(otherCustomer);
        assertThatThrownBy(() -> paymentService.getById(cash.getId()))
                .isInstanceOf(ForbiddenException.class);

        authenticate(customer);
        var refund = refundService.submit(refundRequest(
                bookingReference, cash.getId(), "40.00", UUID.randomUUID().toString()
        ));
        assertThat(refund.getRefundStatus()).isEqualTo(RefundStatus.PENDING);

        authenticate(admin);
        refundService.approve(refund.getId(), new RefundDecisionRequest());
        refundService.process(refund.getId(), new RefundDecisionRequest());
        Payment updated = paymentRepository.findById(cash.getId()).orElseThrow();

        assertThat(updated.getPaymentStatus()).isEqualTo(PaymentStatus.PARTIALLY_REFUNDED);
        assertThat(paymentService.getBalance(bookingReference).getNetPaidAmount())
                .isEqualByComparingTo("160.00");
        assertThat(paymentService.getBalance(bookingReference).getOutstandingBalance())
                .isEqualByComparingTo("40.00");
    }

    private void authenticate(User user) {
        CustomUserDetails principal = new CustomUserDetails(user);
        List<SimpleGrantedAuthority> authorities = new ArrayList<>();
        authorities.add(new SimpleGrantedAuthority("ROLE_" + user.getRole().name()));
        if (user.getRole() == UserRole.STAFF && user.getStaffDuty() != null) {
            authorities.add(new SimpleGrantedAuthority("DUTY_" + user.getStaffDuty().name()));
        }
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                principal, null, authorities
        ));
    }

    private User user(String prefix, UserRole role, StaffDuty duty) {
        User user = new User();
        user.setFullName("Payment Flow " + prefix);
        user.setEmail(prefix + "-" + UUID.randomUUID() + "@example.com");
        user.setPhone("+15550000000");
        user.setPasswordHash("hash");
        user.setRole(role);
        user.setStaffDuty(duty);
        user.setEmailVerified(true);
        user.setActive(true);
        return userRepository.save(user);
    }

    private RoomType roomType() {
        RoomType roomType = new RoomType();
        roomType.setName("Payment Flow Type " + UUID.randomUUID());
        roomType.setCategory(RoomTypeCategory.STANDARD);
        roomType.setBasePrice(new BigDecimal("100.00"));
        roomType.setMaxOccupancy(2);
        roomType.setActive(true);
        return roomTypeRepository.save(roomType);
    }

    private Reservation reservation(User customer, RoomType roomType, BigDecimal totalAmount) {
        LocalDate checkIn = LocalDate.now(ZoneOffset.UTC).plusDays(10);
        Reservation reservation = new Reservation();
        reservation.setBookingReference("RS-PAY-" + UUID.randomUUID());
        reservation.setCustomer(customer);
        reservation.setRoomType(roomType);
        reservation.setCheckInDate(checkIn);
        reservation.setCheckOutDate(checkIn.plusDays(2));
        reservation.setAdults(1);
        reservation.setChildren(0);
        reservation.setGuestCount(1);
        reservation.setRoomQuantity(1);
        reservation.setNightlyRate(new BigDecimal("100.00"));
        reservation.setNumberOfNights(2);
        reservation.setSubtotal(totalAmount);
        reservation.setTaxRate(BigDecimal.ZERO);
        reservation.setTaxAmount(BigDecimal.ZERO);
        reservation.setAdditionalFees(BigDecimal.ZERO);
        reservation.setDiscountAmount(BigDecimal.ZERO);
        reservation.setTotalAmount(totalAmount);
        reservation.setCurrency("USD");
        reservation.setStatus(ReservationStatus.CONFIRMED);
        reservation.setSource(ReservationSource.WEBSITE);
        reservation.setPendingExpiresAt(LocalDateTime.now(ZoneOffset.UTC).plusMinutes(15));
        reservation.setCreatedBy(customer);
        return reservationRepository.saveAndFlush(reservation);
    }

    private CreatePaymentRequest recordRequest(
            String bookingReference,
            String amount,
            PaymentMethod method,
            String idempotencyKey
    ) {
        CreatePaymentRequest request = new CreatePaymentRequest();
        request.setBookingReference(bookingReference);
        request.setAmount(new BigDecimal(amount));
        request.setPaymentMethod(method);
        request.setPaymentType(PaymentType.BALANCE);
        request.setIdempotencyKey(idempotencyKey);
        return request;
    }

    private CreatePaymentIntentRequest intentRequest(
            String bookingReference,
            String amount,
            String idempotencyKey
    ) {
        CreatePaymentIntentRequest request = new CreatePaymentIntentRequest();
        request.setBookingReference(bookingReference);
        request.setAmount(new BigDecimal(amount));
        request.setPaymentType(PaymentType.BALANCE);
        request.setIdempotencyKey(idempotencyKey);
        return request;
    }

    private CreateRefundRequest refundRequest(
            String bookingReference,
            Long paymentId,
            String amount,
            String requestKey
    ) {
        CreateRefundRequest request = new CreateRefundRequest();
        request.setBookingReference(bookingReference);
        request.setPaymentId(paymentId);
        request.setAmount(new BigDecimal(amount));
        request.setReason("Customer canceled stay");
        request.setRequestKey(requestKey);
        return request;
    }
}
