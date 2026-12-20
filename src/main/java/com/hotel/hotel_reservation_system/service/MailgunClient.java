package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.config.MailgunProperties;
import com.hotel.hotel_reservation_system.exception.EmailSendException;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * Sends transactional emails through the Mailgun REST API over HTTPS (port 443),
 * avoiding SMTP ports that are restricted on platforms such as Render.
 */
@Component
public class MailgunClient {
    private static final Logger log = LoggerFactory.getLogger(MailgunClient.class);

    private final MailgunProperties properties;
    private final RestClient restClient;

    @Autowired
    public MailgunClient(MailgunProperties properties) {
        this(properties, configure(properties, RestClient.builder()).build());
    }

    private MailgunClient(MailgunProperties properties, RestClient restClient) {
        this.properties = properties;
        this.restClient = restClient;
    }

    /** Test hook: builds a client around an externally provided (e.g. mocked) RestClient. */
    static MailgunClient createWith(MailgunProperties properties, RestClient restClient) {
        return new MailgunClient(properties, restClient);
    }

    private static RestClient.Builder configure(MailgunProperties properties, RestClient.Builder builder) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(properties.getConnectTimeoutMs()));
        requestFactory.setReadTimeout(Duration.ofMillis(properties.getReadTimeoutMs()));
        return builder.requestFactory(requestFactory);
    }

    @PostConstruct
    void validateConfiguration() {
        if (!properties.isEnabled()) {
            log.info("Mailgun email sending is disabled");
            return;
        }
        List<String> missing = missingConfiguration();
        if (!missing.isEmpty()) {
            log.warn("Mailgun email sending is enabled but missing configuration: {}. Emails will fail until configured.", String.join(", ", missing));
        }
    }

    public boolean isConfigured() {
        return properties.isEnabled() && missingConfiguration().isEmpty();
    }

    private List<String> missingConfiguration() {
        List<String> missing = new ArrayList<>();
        if (isBlank(properties.getApiKey())) missing.add("MAILGUN_API_KEY (mailgun.api-key)");
        if (isBlank(properties.getDomain())) missing.add("MAILGUN_DOMAIN (mailgun.domain)");
        if (isBlank(properties.getFrom())) missing.add("MAILGUN_FROM (mailgun.from)");
        return missing;
    }

    /**
     * Posts a message to {@code POST {baseUrl}/v3/{domain}/messages} using multipart/form-data.
     *
     * @param to      recipient address
     * @param subject message subject
     * @param text    plain-text body (optional, may be {@code null})
     * @param html    HTML body (optional, may be {@code null})
     */
    public void sendMessage(String to, String subject, String text, String html) {
        if (isBlank(to)) {
            throw new EmailSendException("Recipient email address is required");
        }
        if (!properties.isEnabled()) {
            throw new EmailSendException("Mailgun is disabled");
        }

        MultiValueMap<String, Object> form = new LinkedMultiValueMap<>();
        form.add("from", properties.getFrom());
        form.add("to", to);
        form.add("subject", subject);
        if (text != null && !text.isBlank()) {
            form.add("text", text);
        }
        if (html != null && !html.isBlank()) {
            form.add("html", html);
        }

        try {
            restClient.post()
                    .uri(messagesUrl())
                    .header(HttpHeaders.AUTHORIZATION, basicAuth("api", properties.getApiKey()))
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(form)
                    .retrieve()
                    .toEntity(String.class);
            log.info("Sent email '{}'", subject);
        } catch (RestClientResponseException ex) {
            int status = ex.getStatusCode().value();
            log.warn("Mailgun rejected email '{}' with HTTP {}", subject, status);
            if (status == 401 || status == 403) {
                throw new EmailSendException("Mailgun authentication failed. Check MAILGUN_API_KEY.", ex);
            }
            if (status == 400) {
                throw new EmailSendException("Mailgun rejected the email request. Check recipient address and MAILGUN_DOMAIN.", ex);
            }
            throw new EmailSendException("Mailgun API error (HTTP " + status + ")", ex);
        } catch (ResourceAccessException ex) {
            log.warn("Mailgun API timeout or connection failure for email '{}'", subject);
            throw new EmailSendException("Mailgun API request timed out or could not connect", ex);
        } catch (RestClientException ex) {
            log.warn("Mailgun request failed for email '{}': {}", subject, ex.getMessage());
            throw new EmailSendException("Mailgun API request failed", ex);
        }
    }

    private String messagesUrl() {
        String base = properties.getBaseUrl();
        if (base != null && base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base + "/v3/" + properties.getDomain() + "/messages";
    }

    private static String basicAuth(String username, String password) {
        String credentials = username + ":" + (password == null ? "" : password);
        return "Basic " + Base64.getEncoder().encodeToString(credentials.getBytes(StandardCharsets.UTF_8));
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
