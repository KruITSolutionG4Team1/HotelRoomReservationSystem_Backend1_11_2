package com.hotel.hotel_reservation_system.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hotel.hotel_reservation_system.config.TelegramProperties;
import com.hotel.hotel_reservation_system.exception.ServiceUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * Thin client for the Telegram Bot API {@code sendMessage} method.
 * Failures surface as {@link ServiceUnavailableException} so callers can retry or mark FAILED.
 */
@Component
public class TelegramClient {

    private static final Logger log = LoggerFactory.getLogger(TelegramClient.class);

    private final TelegramProperties properties;
    private final RestClient restClient;
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    @org.springframework.beans.factory.annotation.Autowired
    public TelegramClient(TelegramProperties properties) {
        this(properties, buildRestClient(properties));
    }

    TelegramClient(TelegramProperties properties, RestClient restClient) {
        this.properties = properties;
        this.restClient = restClient;
    }

    static RestClient buildRestClient(TelegramProperties properties) {
        return RestClient.builder()
                .baseUrl(properties.getApiBaseUrl())
                .build();
    }

    /**
     * Sends a plain-text message and returns the Telegram {@code message_id}.
     *
     * @throws ServiceUnavailableException when Telegram is unreachable, rejects the call,
     *                                      or the bot token is not configured
     */
    public long sendMessage(Long chatId, String text) {
        String token = properties.getBotToken() == null ? "" : properties.getBotToken().trim();
        if (token.isEmpty()) {
            throw new ServiceUnavailableException("Telegram bot token is not configured");
        }
        try {
            String body = objectMapper.createObjectNode()
                    .put("chat_id", chatId)
                    .put("text", text)
                    .toString();
            String response = restClient.post()
                    .uri(java.net.URI.create(properties.getApiBaseUrl() + "/bot" + token + "/sendMessage"))
                    .header("Content-Type", "application/json")
                    .body(body)
                    .retrieve()
                    .body(String.class);
            return parseMessageId(response);
        } catch (RestClientException e) {
            log.warn("Telegram sendMessage failed for chat {}: {}", chatId, e.getMessage());
            throw new ServiceUnavailableException("Telegram API call failed");
        }
    }

    private long parseMessageId(String response) {
        try {
            JsonNode root = objectMapper.readTree(response == null ? "" : response);
            if (!root.path("ok").asBoolean(false)) {
                throw new ServiceUnavailableException("Telegram API returned an error payload");
            }
            long messageId = root.path("result").path("message_id").asLong(-1L);
            if (messageId < 0) {
                throw new ServiceUnavailableException("Telegram API response is missing message_id");
            }
            return messageId;
        } catch (com.fasterxml.jackson.core.JsonProcessingException e) {
            throw new ServiceUnavailableException("Telegram API returned an unparsable response");
        }
    }
}
