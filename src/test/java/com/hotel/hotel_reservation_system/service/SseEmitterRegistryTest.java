package com.hotel.hotel_reservation_system.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

class SseEmitterRegistryTest {

    private SseEmitterRegistry registry;

    @BeforeEach
    void setUp() {
        registry = new SseEmitterRegistry();
    }

    @Test
    void registerTracksConnectionForUser() {
        SseEmitter emitter = registry.register(7L);

        assertThat(emitter).isNotNull();
        assertThat(registry.hasConnection(7L)).isTrue();
        assertThat(registry.connectionCount()).isEqualTo(1);
    }

    @Test
    void registerReplacesPreviousConnectionForSameUser() {
        registry.register(7L);
        registry.register(7L);

        assertThat(registry.connectionCount()).isEqualTo(1);
    }

    @Test
    void registerKeepsConnectionsForDifferentUsers() {
        registry.register(7L);
        registry.register(8L);

        assertThat(registry.connectionCount()).isEqualTo(2);
    }

    @Test
    void sendToUserWithoutConnectionIsSilentlyIgnored() {
        assertThatCode(() -> registry.send(99L, "notification", Map.of("id", 1)))
                .doesNotThrowAnyException();
        assertThat(registry.connectionCount()).isZero();
    }

    @Test
    void sendToConnectedUserDoesNotThrow() {
        registry.register(7L);

        assertThatCode(() -> registry.send(7L, "notification", Map.of("id", 1, "title", "Paid")))
                .doesNotThrowAnyException();
    }

    @Test
    void pingAllDoesNotThrowWithOrWithoutConnections() {
        registry.register(7L);

        assertThatCode(registry::pingAll).doesNotThrowAnyException();
        assertThat(registry.connectionCount()).isEqualTo(1);
    }
}
