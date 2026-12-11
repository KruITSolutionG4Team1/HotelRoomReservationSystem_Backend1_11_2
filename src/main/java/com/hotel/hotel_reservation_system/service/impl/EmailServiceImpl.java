package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.service.EmailService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class EmailServiceImpl implements EmailService {
    private static final Logger log = LoggerFactory.getLogger(EmailServiceImpl.class);

    private final JavaMailSender mailSender;

    @Value("${spring.mail.username:}")
    private String from;

    @Override
    public void sendVerificationEmail(String to, String verificationLink) {
        send(to, "Verify your StayZen account",
                "Please verify your email by opening this link: " + verificationLink);
    }

    @Override
    public void sendPasswordResetEmail(String to, String resetLink) {
        send(to, "Reset your StayZen password",
                "Use this link to reset your password: " + resetLink);
    }

    private void send(String to, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        if (from != null && !from.isBlank()) {
            message.setFrom(from);
        }
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        mailSender.send(message);
        log.info("Sent email '{}' to {}", subject, to);
    }
}
