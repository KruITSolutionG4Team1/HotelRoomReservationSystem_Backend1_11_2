package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.config.MailgunProperties;
import com.hotel.hotel_reservation_system.exception.EmailSendException;
import com.hotel.hotel_reservation_system.service.impl.EmailServiceImpl;
import com.hotel.hotel_reservation_system.util.EmailTemplateEngine;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/**
 * Mailgun HTTP calls are fully mocked - no real emails are ever sent.
 */
class MailgunEmailServiceTest {

    private static final String ENDPOINT =
            "https://api.mailgun.net/v3/sandbox.example.mailgun.org/messages";

    private MailgunProperties properties;
    private MockRestServiceServer server;
    private MailgunClient client;
    private EmailServiceImpl emailService;

    @BeforeEach
    void setUp() {
        properties = new MailgunProperties();
        properties.setEnabled(true);
        properties.setApiKey("test-api-key");
        properties.setDomain("sandbox.example.mailgun.org");
        properties.setFrom("StayZen <no-reply@sandbox.example.mailgun.org>");

        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        client = MailgunClient.createWith(properties, builder.build());
        emailService = new EmailServiceImpl(client, new EmailTemplateEngine());
        ReflectionTestUtils.setField(emailService, "frontendBaseUrl", "http://localhost:3000");
    }

    @Test
    void sendsMultipartMessageWithBasicAuthOverHttps() {
        server.expect(requestTo(ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header(HttpHeaders.AUTHORIZATION, basicAuth("api", "test-api-key")))
                .andExpect(header(HttpHeaders.CONTENT_TYPE, startsWith(MediaType.MULTIPART_FORM_DATA_VALUE)))
                .andExpect(content().string(containsString("name=\"from\"")))
                .andExpect(content().string(containsString("name=\"to\"")))
                .andExpect(content().string(containsString("user@example.com")))
                .andExpect(content().string(containsString("name=\"subject\"")))
                .andExpect(content().string(containsString("name=\"html\"")))
                .andExpect(content().string(containsString("name=\"text\"")))
                .andRespond(withSuccess("{\"id\":\"abc\",\"message\":\"Queued\"}", MediaType.APPLICATION_JSON));

        emailService.sendVerificationEmail("user@example.com", "Test User",
                "http://localhost:3000/verify-email?token=raw-token");

        server.verify();
    }

    @Test
    void otpEmailContainsCodeAndHtmlTemplate() {
        server.expect(requestTo(ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string(containsString("123456")))
                .andExpect(content().string(containsString("<!DOCTYPE html>")))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        emailService.sendOtpVerificationEmail("user@example.com", "Test User", "123456", 10);

        server.verify();
    }

    @Test
    void invalidApiKeyMapsToAuthenticationError() {
        server.expect(requestTo(ENDPOINT))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED)
                        .body("{\"message\":\"Authentication failed\"}")
                        .contentType(MediaType.APPLICATION_JSON));

        EmailSendException ex = assertThrows(EmailSendException.class,
                () -> emailService.sendText("user@example.com", "Subject", "body"));
        assertTrue(ex.getMessage().contains("authentication"), ex.getMessage());
    }

    @Test
    void invalidRecipientMapsToRejectedRequestError() {
        server.expect(requestTo(ENDPOINT))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .body("{\"message\":\"bad address\"}")
                        .contentType(MediaType.APPLICATION_JSON));

        EmailSendException ex = assertThrows(EmailSendException.class,
                () -> emailService.sendText("not-an-email", "Subject", "body"));
        assertTrue(ex.getMessage().contains("rejected"), ex.getMessage());
    }

    @Test
    void serverErrorMapsToMailgunApiError() {
        server.expect(requestTo(ENDPOINT))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        EmailSendException ex = assertThrows(EmailSendException.class,
                () -> emailService.sendText("user@example.com", "Subject", "body"));
        assertTrue(ex.getMessage().contains("HTTP 500"), ex.getMessage());
    }

    @Test
    void timeoutMapsToMailgunApiError() {
        server.expect(requestTo(ENDPOINT))
                .andRespond(request -> {
                    throw new ResourceAccessException("I/O error: connect timed out");
                });

        EmailSendException ex = assertThrows(EmailSendException.class,
                () -> emailService.sendText("user@example.com", "Subject", "body"));
        assertTrue(ex.getMessage().contains("timed out") || ex.getMessage().contains("failed"), ex.getMessage());
    }

    @Test
    void disabledMailgunSkipsHttpCallEntirely() {
        properties.setEnabled(false);

        assertDoesNotThrow(() -> emailService.sendVerificationEmail("user@example.com", "Test User", "http://localhost:3000/v"));
        server.verify();
    }

    @Test
    void missingRequiredConfigurationFailsFastWhenEnabled() {
        MailgunProperties blank = new MailgunProperties();
        blank.setEnabled(true);
        blank.setApiKey("");
        blank.setDomain("");
        blank.setFrom("");

        MailgunClient invalid = MailgunClient.createWith(blank, RestClient.builder().build());
        IllegalStateException ex = assertThrows(IllegalStateException.class, invalid::validateConfiguration);
        assertTrue(ex.getMessage().contains("MAILGUN_API_KEY"));
        assertTrue(ex.getMessage().contains("MAILGUN_DOMAIN"));
        assertTrue(ex.getMessage().contains("MAILGUN_FROM"));
    }

    @Test
    void validConfigurationPassesValidation() {
        assertDoesNotThrow(client::validateConfiguration);
    }

    @Test
    void sendTextSendsOnlyTextField() {
        server.expect(requestTo(ENDPOINT))
                .andExpect(content().string(containsString("plain body")))
                .andExpect(content().string(containsString("name=\"text\"")))
                .andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

        emailService.sendText("user@example.com", "Subject", "plain body");

        server.verify();
    }

    private static String basicAuth(String username, String password) {
        return "Basic " + Base64.getEncoder()
                .encodeToString((username + ":" + password).getBytes(StandardCharsets.UTF_8));
    }

    private static org.hamcrest.Matcher<String> startsWith(String prefix) {
        return org.hamcrest.Matchers.startsWith(prefix);
    }

    private static org.hamcrest.Matcher<String> containsString(String value) {
        return org.hamcrest.Matchers.containsString(value);
    }
}
