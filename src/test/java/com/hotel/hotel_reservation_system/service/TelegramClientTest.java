package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.config.TelegramProperties;
import com.hotel.hotel_reservation_system.exception.ServiceUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import org.springframework.http.HttpStatus;

class TelegramClientTest {

    private static final String API_BASE = "https://telegram.test";
    private static final String TOKEN = "123456:TEST-TOKEN";
    private static final String SEND_URL = API_BASE + "/bot" + TOKEN + "/sendMessage";

    private MockRestServiceServer server;
    private TelegramClient client;

    @BeforeEach
    void setUp() {
        TelegramProperties properties = new TelegramProperties();
        properties.setEnabled(true);
        properties.setBotToken(TOKEN);
        properties.setApiBaseUrl(API_BASE);
        RestClient.Builder builder = RestClient.builder().baseUrl(API_BASE);
        server = MockRestServiceServer.bindTo(builder).build();
        client = new TelegramClient(properties, builder.build());
    }

    @Test
    void sendMessagePostsChatAndTextAndReturnsMessageId() {
        server.expect(requestTo(SEND_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().json("""
                        {"chat_id":42,"text":"StayZen\\nBooking confirmed\\nRS-1 is confirmed"}
                        """))
                .andRespond(withSuccess("""
                        {"ok":true,"result":{"message_id":987,"chat":{"id":42}}}
                        """, MediaType.APPLICATION_JSON));

        long messageId = client.sendMessage(42L, "StayZen\nBooking confirmed\nRS-1 is confirmed");

        assertThat(messageId).isEqualTo(987L);
        server.verify();
    }

    @Test
    void sendMessageThrowsServiceUnavailableOnTelegramErrorResponse() {
        server.expect(requestTo(SEND_URL))
                .andRespond(withSuccess("""
                        {"ok":false,"error_code":400,"description":"chat not found"}
                        """, MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.sendMessage(42L, "hello"))
                .isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void sendMessageThrowsServiceUnavailableOnHttpError() {
        server.expect(requestTo(SEND_URL))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));

        assertThatThrownBy(() -> client.sendMessage(42L, "hello"))
                .isInstanceOf(ServiceUnavailableException.class);
    }

    @Test
    void sendMessageThrowsWhenTokenMissing() {
        TelegramProperties withoutToken = new TelegramProperties();
        withoutToken.setEnabled(true);
        withoutToken.setBotToken("");
        TelegramClient tokenless = new TelegramClient(withoutToken);

        assertThatThrownBy(() -> tokenless.sendMessage(42L, "hello"))
                .isInstanceOf(ServiceUnavailableException.class)
                .hasMessageContaining("token");
    }
}
