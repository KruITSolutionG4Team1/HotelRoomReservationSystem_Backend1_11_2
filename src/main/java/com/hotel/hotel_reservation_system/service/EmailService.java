package com.hotel.hotel_reservation_system.service;

public interface EmailService {
    void sendVerificationEmail(String to, String userName, String verificationLink);

    void sendOtpVerificationEmail(String to, String userName, String code, int expirationMinutes);

    void sendPasswordResetEmail(String to, String userName, String resetLink);

    void sendPasswordResetConfirmationEmail(String to, String userName);

    void sendWelcomeEmail(String to, String fullName);

    void sendText(String to, String subject, String text);

    void sendHtml(String to, String subject, String html);
}
