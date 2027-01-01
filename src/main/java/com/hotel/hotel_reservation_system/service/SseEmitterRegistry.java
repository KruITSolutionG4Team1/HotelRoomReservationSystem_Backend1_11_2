package com.hotel.hotel_reservation_system.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.io.IOException;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory registry of live SSE connections, one per user.
 * Used by {@code GET /api/v1/notifications/stream} to push realtime in-app notifications.
 */
@Component
public class SseEmitterRegistry {

    private static final Logger log = LoggerFactory.getLogger(SseEmitterRegistry.class);

    /** No timeout — connections are kept alive by the periodic ping. */
    private static final long EMITTER_TIMEOUT_MS = 0L;
    private static final long PING_INTERVAL_MS = 25_000L;

    private final Map<Long, SseEmitter> emitters = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    /**
     * Registers a new stream for the user, replacing any previous connection.
     * Sends an initial {@code connected} event so the client knows the stream is live.
     */
    public SseEmitter register(Long userId) {
        SseEmitter emitter = new SseEmitter(EMITTER_TIMEOUT_MS);
        SseEmitter previous = emitters.put(userId, emitter);
        if (previous != null) {
            previous.complete();
        }
        emitter.onCompletion(() -> emitters.remove(userId, emitter));
        emitter.onTimeout(() -> emitters.remove(userId, emitter));
        emitter.onError(e -> emitters.remove(userId, emitter));
        try {
            emitter.send(SseEmitter.event().name("connected").data("{\"userId\":" + userId + "}"));
        } catch (IOException | IllegalStateException e) {
            emitters.remove(userId, emitter);
        }
        return emitter;
    }

    /**
     * Pushes a named event with a JSON payload to the user's live stream.
     * Silently no-ops when the user has no open connection; a broken connection
     * is dropped from the registry so it never disrupts the calling business flow.
     */
    public void send(Long userId, String eventName, Object payload) {
        SseEmitter emitter = emitters.get(userId);
        if (emitter == null) {
            return;
        }
        try {
            String json = objectMapper.writeValueAsString(payload);
            emitter.send(SseEmitter.event().name(eventName).data(json));
        } catch (IOException | IllegalStateException e) {
            emitters.remove(userId, emitter);
            emitter.completeWithError(e);
        }
    }

    /** Keep-alive ping so proxies do not idle-close the stream. */
    @Scheduled(fixedRate = PING_INTERVAL_MS)
    public void pingAll() {
        emitters.forEach((userId, emitter) -> {
            try {
                emitter.send(SseEmitter.event().comment("ping"));
            } catch (IOException | IllegalStateException e) {
                emitters.remove(userId, emitter);
            }
        });
    }

    public boolean hasConnection(Long userId) {
        return emitters.containsKey(userId);
    }

    public int connectionCount() {
        return emitters.size();
    }
}
