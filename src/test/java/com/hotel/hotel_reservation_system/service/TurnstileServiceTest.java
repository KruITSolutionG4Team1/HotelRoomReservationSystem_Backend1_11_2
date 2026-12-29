package com.hotel.hotel_reservation_system.service;

import com.hotel.hotel_reservation_system.config.TurnstileProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class TurnstileServiceTest {

    private static final String VERIFY_URL = "https://challenges.cloudflare.com/turnstile/v0/siteverify";

    private TurnstileProperties properties;
    private MockRestServiceServer server;
    private TurnstileService service;

    @BeforeEach
    void setUp() {
        properties = new TurnstileProperties();
        properties.setSecretKey("test-secret");
        RestClient.Builder builder = RestClient.builder();
        server = MockRestServiceServer.bindTo(builder).build();
        service = TurnstileService.createWith(properties, builder.build());
    }

    @Test
    void disabledPassesEverythingWithoutCallingCloudflare() {
        properties.setEnabled(false);

        assertThat(service.verify(null, "127.0.0.1")).isTrue();
        assertThat(service.verify("", "127.0.0.1")).isTrue();
        assertThat(service.verify("any-token", "127.0.0.1")).isTrue();

        server.verify();
    }

    @Test
    void missingTokenFailsWhenEnabled() {
        properties.setEnabled(true);

        assertThat(service.verify(null, "127.0.0.1")).isFalse();
        assertThat(service.verify("   ", "127.0.0.1")).isFalse();
    }

    @Test
    void validTokenSucceeds() {
        properties.setEnabled(true);
        server.expect(requestTo(VERIFY_URL))
                .andExpect(method(HttpMethod.POST))
                .andExpect(content().string("secret=test-secret&response=token-123&remoteip=203.0.113.7"))
                .andRespond(withSuccess("{\"success\":true,\"challenge_ts\":\"2026-12-26T10:00:00Z\"}",
                        MediaType.APPLICATION_JSON));

        assertThat(service.verify("token-123", "203.0.113.7")).isTrue();
        server.verify();
    }

    @Test
    void rejectedTokenFails() {
        properties.setEnabled(true);
        server.expect(requestTo(VERIFY_URL))
                .andRespond(withSuccess("{\"success\":false,\"error-codes\":[\"invalid-input-response\"]}",
                        MediaType.APPLICATION_JSON));

        assertThat(service.verify("bad-token", null)).isFalse();
        server.verify();
    }

    @Test
    void networkErrorFailsClosed() {
        properties.setEnabled(true);
        server.expect(requestTo(VERIFY_URL))
                .andRespond(withServerError());

        assertThat(service.verify("token-123", null)).isFalse();
        server.verify();
    }
}
