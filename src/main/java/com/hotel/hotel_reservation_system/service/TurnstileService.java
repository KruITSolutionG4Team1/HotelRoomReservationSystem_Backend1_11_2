package com.hotel.hotel_reservation_system.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.hotel.hotel_reservation_system.config.TurnstileProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Duration;

/**
 * Verifies Cloudflare Turnstile tokens server-side via the siteverify API.
 * Disabled by default: when {@code app.turnstile.enabled=false} every request
 * is treated as verified (development and automated tests).
 */
@Service
public class TurnstileService {
    private static final Logger log = LoggerFactory.getLogger(TurnstileService.class);

    private final TurnstileProperties properties;
    private final RestClient restClient;

    @Autowired
    public TurnstileService(TurnstileProperties properties) {
        this(properties, configure(properties, RestClient.builder()).build());
    }

    private TurnstileService(TurnstileProperties properties, RestClient restClient) {
        this.properties = properties;
        this.restClient = restClient;
    }

    /** Test hook: builds a service around an externally provided (e.g. mocked) RestClient. */
    static TurnstileService createWith(TurnstileProperties properties, RestClient restClient) {
        return new TurnstileService(properties, restClient);
    }

    private static RestClient.Builder configure(TurnstileProperties properties, RestClient.Builder builder) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(properties.getTimeoutMs()));
        requestFactory.setReadTimeout(Duration.ofMillis(properties.getTimeoutMs()));
        return builder.requestFactory(requestFactory);
    }

    /**
     * @param token    value of the {@code X-Turnstile-Token} request header (may be null)
     * @param remoteIp client address, forwarded to Cloudflare as {@code remoteip}
     * @return true when verification passes or Turnstile is disabled; fails closed on
     *         missing tokens, rejected tokens and network errors
     */
    public boolean verify(String token, String remoteIp) {
        if (!properties.isEnabled()) {
            return true;
        }
        if (token == null || token.isBlank()) {
            return false;
        }
        try {
            MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
            form.add("secret", properties.getSecretKey());
            form.add("response", token);
            if (remoteIp != null && !remoteIp.isBlank()) {
                form.add("remoteip", remoteIp);
            }
            TurnstileResult result = restClient.post()
                    .uri(properties.getVerifyUrl())
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .body(form)
                    .retrieve()
                    .body(TurnstileResult.class);
            return result != null && result.success();
        } catch (RestClientException ex) {
            log.warn("Turnstile siteverify call failed: {}", ex.getMessage());
            return false;
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record TurnstileResult(boolean success) {
    }
}
