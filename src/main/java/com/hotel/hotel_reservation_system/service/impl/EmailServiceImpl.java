package com.hotel.hotel_reservation_system.service.impl;

import com.hotel.hotel_reservation_system.service.EmailService;
import com.hotel.hotel_reservation_system.service.MailgunClient;
import com.hotel.hotel_reservation_system.util.EmailTemplateEngine;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.time.Year;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class EmailServiceImpl implements EmailService {

    private static final String APP_NAME = "StayZen";

    private final MailgunClient mailgunClient;
    private final EmailTemplateEngine templateEngine;

    @Value("${app.frontend.base-url:http://localhost:3000}")
    private String frontendBaseUrl;

    @Override
    public void sendVerificationEmail(String to, String userName, String verificationLink) {
        String name = normalizeName(userName);
        String html = templateEngine.render("verification", Map.of(
                "appName", APP_NAME,
                "userName", name,
                "actionUrl", verificationLink,
                "expiryHours", "24",
                "year", String.valueOf(Year.now().getValue())
        ));
        String text = "Hi " + name + ",\n\n"
                + "Verify your " + APP_NAME + " account by opening this link: " + verificationLink
                + "\n\nThis link expires in 24 hours. If you did not create an account, you can ignore this email."
                + "\n\n— " + APP_NAME;
        mailgunClient.sendMessage(to, "Verify your " + APP_NAME + " account", text, html);
    }

    @Override
    public void sendOtpVerificationEmail(String to, String userName, String code, int expirationMinutes) {
        String name = normalizeName(userName);
        String html = templateEngine.render("otp", Map.of(
                "appName", APP_NAME,
                "userName", name,
                "code", code,
                "expiryMinutes", String.valueOf(expirationMinutes),
                "year", String.valueOf(Year.now().getValue())
        ));
        String text = "Hi " + name + ",\n\n"
                + "Your " + APP_NAME + " verification code is: " + code
                + "\n\nIt expires in " + expirationMinutes + " minutes. Do not share this code with anyone."
                + "\n\nIf you did not request this code, you can ignore this email."
                + "\n\n— " + APP_NAME;
        mailgunClient.sendMessage(to, "Your " + APP_NAME + " verification code", text, html);
    }

    @Override
    public void sendPasswordResetEmail(String to, String userName, String resetLink) {
        String name = normalizeName(userName);
        String html = templateEngine.render("forgot-password", Map.of(
                "appName", APP_NAME,
                "userName", name,
                "actionUrl", resetLink,
                "expiryMinutes", "15",
                "year", String.valueOf(Year.now().getValue())
        ));
        String text = "Hi " + name + ",\n\n"
                + "Reset your " + APP_NAME + " password by opening this link: " + resetLink
                + "\n\nThis link expires in 15 minutes. If you did not request a password reset, you can ignore this email."
                + "\n\n— " + APP_NAME;
        mailgunClient.sendMessage(to, "Reset your " + APP_NAME + " password", text, html);
    }

    @Override
    public void sendPasswordResetConfirmationEmail(String to, String userName) {
        String name = normalizeName(userName);
        String html = templateEngine.render("reset-confirmation", Map.of(
                "appName", APP_NAME,
                "userName", name,
                "year", String.valueOf(Year.now().getValue())
        ));
        String text = "Hi " + name + ",\n\n"
                + "Your " + APP_NAME + " password has been changed successfully."
                + "\n\nIf you did not perform this change, contact support immediately."
                + "\n\n— " + APP_NAME;
        mailgunClient.sendMessage(to, "Your " + APP_NAME + " password was changed", text, html);
    }

    @Override
    public void sendWelcomeEmail(String to, String fullName) {
        String name = normalizeName(fullName);
        String loginUrl = frontendBaseUrl + "/login";
        String html = templateEngine.render("welcome", Map.of(
                "appName", APP_NAME,
                "userName", name,
                "actionUrl", loginUrl,
                "year", String.valueOf(Year.now().getValue())
        ));
        String text = "Hi " + name + ",\n\n"
                + "Welcome to " + APP_NAME + "! Your email is verified and your account is ready."
                + "\n\nSign in here: " + loginUrl
                + "\n\n— " + APP_NAME;
        mailgunClient.sendMessage(to, "Welcome to " + APP_NAME + "!", text, html);
    }

    @Override
    public void sendText(String to, String subject, String text) {
        mailgunClient.sendMessage(to, subject, text, null);
    }

    @Override
    public void sendHtml(String to, String subject, String html) {
        mailgunClient.sendMessage(to, subject, null, html);
    }

    private static String normalizeName(String name) {
        return name == null || name.isBlank() ? "there" : name.trim();
    }
}
