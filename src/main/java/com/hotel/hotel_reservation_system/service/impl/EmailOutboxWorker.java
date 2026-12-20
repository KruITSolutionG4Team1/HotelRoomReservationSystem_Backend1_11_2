package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.enums.EmailStatus;
import com.hotel.hotel_reservation_system.model.EmailOutBox;
import com.hotel.hotel_reservation_system.repository.EmailOutBoxRepository;
import com.hotel.hotel_reservation_system.service.MailgunClient;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class EmailOutboxWorker {
    private static final Logger log = LoggerFactory.getLogger(EmailOutboxWorker.class);

    private final EmailOutBoxRepository emailOutBoxRepository;
    private final MailgunClient mailgunClient;

    @Value("${app.mail.outbox.batch-size:20}")
    private int batchSize;
    @Value("${app.mail.outbox.max-attempts:5}")
    private int maxAttempts;
    @Value("${app.mail.outbox.retry-delay-seconds:60}")
    private long retryDelaySeconds;

    @Scheduled(fixedDelayString = "${app.mail.outbox.fixed-delay-ms:15000}")
    @Transactional
    public void processPending() {
        if (!mailgunClient.isConfigured()) {
            return;
        }
        LocalDateTime now = nowUtc();
        List<EmailOutBox> batch = emailOutBoxRepository.findByStatusInAndScheduledAtLessThanEqualOrderByCreatedAtAsc(
                List.of(EmailStatus.PENDING), now, PageRequest.of(0, Math.max(1, batchSize)));
        for (EmailOutBox item : batch) {
            if (item.getRetryCount() != null && item.getRetryCount() >= Math.max(1, maxAttempts)) {
                continue;
            }
            try {
                Map<String, Object> payload = item.getPayload();
                String text = payload == null ? null : asString(payload.get("text"));
                String html = payload == null ? null : asString(payload.get("html"));
                mailgunClient.sendMessage(item.getRecipientEmail(), item.getSubject(), text, html);
                item.setStatus(EmailStatus.SENT);
                item.setSentAt(nowUtc());
                item.setLastError(null);
            } catch (RuntimeException ex) {
                int attempts = (item.getRetryCount() == null ? 0 : item.getRetryCount()) + 1;
                item.setRetryCount(attempts);
                item.setLastError(truncate(ex.getMessage()));
                if (attempts >= Math.max(1, maxAttempts)) {
                    item.setStatus(EmailStatus.FAILED);
                    log.warn("Email outbox {} failed permanently after {} attempts", item.getId(), attempts);
                } else {
                    item.setStatus(EmailStatus.PENDING);
                    item.setScheduledAt(nowUtc().plusSeconds(Math.max(5, retryDelaySeconds) * attempts));
                    log.warn("Email outbox {} send failed (attempt {}/{}), will retry", item.getId(), attempts, maxAttempts);
                }
            }
        }
    }

    private static String asString(Object value) {
        return value == null ? null : String.valueOf(value);
    }

    private static String truncate(String value) {
        if (value == null) return null;
        return value.length() > 1000 ? value.substring(0, 1000) : value;
    }

    private static LocalDateTime nowUtc() {
        return LocalDateTime.now(ZoneOffset.UTC);
    }
}
