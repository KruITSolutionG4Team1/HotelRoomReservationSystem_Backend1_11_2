package com.hotel.hotel_reservation_system.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hotel.hotel_reservation_system.config.NLBankProperties;
import com.hotel.hotel_reservation_system.exception.BadRequestException;
import com.hotel.hotel_reservation_system.exception.ConflictException;
import com.hotel.hotel_reservation_system.exception.ServiceUnavailableException;
import com.fasterxml.jackson.annotation.JsonProperty;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import java.time.Duration;

/**
 * Client for the NL Bank sandbox Merchant Payment API.
 * Create a payment intent, then verify it from the backend before marking any order paid.
 */
@Component
public class NLBankClient {

    public static final String CREATE_PATH = "/api/v1/payment-intents";
    public static final String GET_PATH = "/api/v1/payment-intents/";

    private final NLBankProperties properties;
    private final RestClient restClient;
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @Autowired
    public NLBankClient(NLBankProperties properties) {
        this(properties, buildRestClient(properties));
    }

    NLBankClient(NLBankProperties properties, RestClient restClient) {
        this.properties = properties;
        this.restClient = restClient;
    }

    static RestClient buildRestClient(NLBankProperties properties) {
        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(properties.getConnectTimeoutMs()));
        requestFactory.setReadTimeout(Duration.ofMillis(properties.getReadTimeoutMs()));
        return RestClient.builder()
                .baseUrl(properties.getApiUrl())
                .requestFactory(requestFactory)
                .defaultHeader("Authorization", "Bearer " + properties.getApiKey())
                .defaultHeader("Accept", MediaType.APPLICATION_JSON_VALUE)
                .defaultHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                .build();
    }

    /**
     * POST /api/v1/payment-intents — returns the hosted checkout URL.
     * The idempotency key must be stable per order so safe retries return the same intent.
     */
    public NLBankIntent createIntent(long amountMinor, String currency, String externalOrderId,
                                     String description, String idempotencyKey) {
        CreateRequest body = new CreateRequest(amountMinor, currency, externalOrderId, description);
        try {
            return restClient.post()
                    .uri(CREATE_PATH)
                    .header("Idempotency-Key", idempotencyKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(NLBankIntent.class);
        } catch (HttpStatusCodeException exception) {
            throw mapError(exception);
        } catch (ResourceAccessException exception) {
            throw new ServiceUnavailableException("NL Bank is unreachable or timed out; please try again");
        }
    }

    /** GET /api/v1/payment-intents/{id} — trusted payment status from the bank. */
    public NLBankIntent getIntent(String intentId) {
        try {
            return restClient.get()
                    .uri(GET_PATH + intentId)
                    .retrieve()
                    .body(NLBankIntent.class);
        } catch (HttpStatusCodeException exception) {
            throw mapError(exception);
        } catch (ResourceAccessException exception) {
            throw new ServiceUnavailableException("NL Bank is unreachable or timed out; please try again");
        }
    }

    private RuntimeException mapError(HttpStatusCodeException exception) {
        String code = extractErrorCode(exception.getResponseBodyAsString());
        int status = exception.getStatusCode().value();
        return switch (status) {
            case 401 -> new BadRequestException("NL Bank rejected the API key (INVALID_API_KEY)");
            case 403 -> new BadRequestException("NL Bank API key lacks the required scope (INSUFFICIENT_SCOPE)");
            case 409 -> new ConflictException("NL Bank rejected the request: " + code);
            case 422 -> new BadRequestException("NL Bank validation error: " + code
                    + " (amount must be an integer of minor units)");
            case 503 -> new ServiceUnavailableException("NL Bank hosted checkout is unavailable (CHECKOUT_UNAVAILABLE)");
            default -> status >= 500
                    ? new ServiceUnavailableException("NL Bank returned a server error; please try again")
                    : new BadRequestException("NL Bank rejected the request: " + code);
        };
    }

    private String extractErrorCode(String body) {
        if (body == null || body.isBlank()) {
            return "UNKNOWN_ERROR";
        }
        try {
            com.fasterxml.jackson.databind.JsonNode node = objectMapper.readTree(body);
            com.fasterxml.jackson.databind.JsonNode error = node.path("error").path("code");
            if (!error.isMissingNode() && !error.isNull()) {
                return error.asText();
            }
            com.fasterxml.jackson.databind.JsonNode message = node.path("message");
            if (!message.isMissingNode() && !message.isNull() && !message.asText().isBlank()) {
                return message.asText();
            }
        } catch (Exception ignored) {
            // fall through to generic code
        }
        return "UNKNOWN_ERROR";
    }

    /** Expected merchant order reference: stable per payment intent, unique per merchant. */
    public static String externalOrderIdFor(String idempotencyKey) {
        return idempotencyKey;
    }

    public record CreateRequest(
            @JsonProperty("amount_minor") long amountMinor,
            String currency,
            @JsonProperty("external_order_id") String externalOrderId,
            String description) {
    }

    /**
     * Payment intent as returned by NL Bank. Dates are kept as raw ISO strings
     * because the sandbox serializes them with varying precision.
     */
    public record NLBankIntent(
            @JsonProperty("id") String id,
            @JsonProperty("merchant_id") String merchantId,
            @JsonProperty("external_order_id") String externalOrderId,
            @JsonProperty("amount_minor") Long amountMinor,
            @JsonProperty("currency") String currency,
            @JsonProperty("status") String status,
            @JsonProperty("checkout_url") String checkoutUrl,
            @JsonProperty("expires_at") String expiresAt) {
    }
}
