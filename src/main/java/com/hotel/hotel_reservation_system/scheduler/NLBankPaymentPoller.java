package com.hotel.hotel_reservation_system.scheduler;

import com.hotel.hotel_reservation_system.config.NLBankProperties;
import com.hotel.hotel_reservation_system.enums.PaymentStatus;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ServiceUnavailableException;
import com.hotel.hotel_reservation_system.model.Payment;
import com.hotel.hotel_reservation_system.repository.PaymentRepository;
import com.hotel.hotel_reservation_system.service.PaymentService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Auto-verifies pending NL Bank payments by polling the bank from the backend,
 * so customers never have to click "I paid". Payments stop being polled after
 * {@code app.payment.nlbank.poll-max-age-ms} (checkout expires after 15 minutes).
 */
@Component
@RequiredArgsConstructor
public class NLBankPaymentPoller {

    private static final Logger log = LoggerFactory.getLogger(NLBankPaymentPoller.class);

    private final NLBankProperties properties;
    private final PaymentRepository paymentRepository;
    private final PaymentService paymentService;

    /** Payments that hit a non-retryable verification problem (mismatch, balance change). */
    private final Set<Long> skippedPayments = ConcurrentHashMap.newKeySet();

    @Scheduled(fixedDelayString = "${app.payment.nlbank.poll-interval-ms:5000}")
    public void autoVerifyPendingPayments() {
        if (!properties.isEnabled() || !properties.isConfigured()) {
            return;
        }
        LocalDateTime cutoff = LocalDateTime.now(ZoneOffset.UTC)
                .minus(properties.getPollMaxAgeMs(), java.time.temporal.ChronoUnit.MILLIS);
        List<Payment> pending = paymentRepository
                .findByPaymentStatusAndNlbankCheckoutUrlNotNullAndCreatedAtAfter(
                        PaymentStatus.PENDING, cutoff);
        for (Payment payment : pending) {
            Long paymentId = payment.getId();
            if (paymentId == null || skippedPayments.contains(paymentId)) {
                continue;
            }
            try {
                paymentService.reconcileNLBankPayment(paymentId);
            } catch (ServiceUnavailableException exception) {
                log.debug("NL Bank auto-verify deferred for payment {}: {}", paymentId, exception.getMessage());
            } catch (ConflictException | BadRequestException exception) {
                log.warn("NL Bank auto-verify stopped for payment {}: {}", paymentId, exception.getMessage());
                skippedPayments.add(paymentId);
            } catch (RuntimeException exception) {
                log.warn("NL Bank auto-verify failed for payment {}: {}", paymentId, exception.getMessage());
                skippedPayments.add(paymentId);
            }
        }
    }
}
