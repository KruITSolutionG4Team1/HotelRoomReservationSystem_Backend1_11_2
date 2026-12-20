package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.enums.EmailStatus;
import com.hotel.hotel_reservation_system.model.EmailOutBox;
import com.hotel.hotel_reservation_system.repository.EmailOutBoxRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class EmailOutboxService {
    private final EmailOutBoxRepository emailOutBoxRepository;

    @Transactional
    public void enqueue(String recipient, String subject, String textBody, String htmlBody) {
        EmailOutBox item = new EmailOutBox();
        item.setRecipientEmail(recipient);
        item.setSubject(subject);
        item.setTemplateName("direct");
        item.setPayload(Map.of("text", textBody == null ? "" : textBody, "html", htmlBody == null ? "" : htmlBody));
        item.setStatus(EmailStatus.PENDING);
        item.setRetryCount(0);
        item.setScheduledAt(LocalDateTime.now(ZoneOffset.UTC));
        emailOutBoxRepository.save(item);
    }
}
