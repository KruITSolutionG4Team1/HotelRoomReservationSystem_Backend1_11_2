package com.hotel.hotel_reservation_system.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hotel.hotel_reservation_system.dto.response.common.ApiResponse;
import com.hotel.hotel_reservation_system.service.TurnstileService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Set;

/**
 * Requires a valid Cloudflare Turnstile token (header {@code X-Turnstile-Token})
 * on the bot-prone public auth endpoints when Turnstile is enabled.
 * Inactive when {@code app.turnstile.enabled=false} (development and tests).
 */
@Component
public class TurnstileFilter extends OncePerRequestFilter {

    public static final String TOKEN_HEADER = "X-Turnstile-Token";

    private static final Set<String> PROTECTED_PATHS = Set.of(
            "/api/v1/auth/register",
            "/api/v1/auth/login",
            "/api/v1/auth/forgot-password",
            "/api/v1/auth/request-otp",
            "/api/v1/auth/resend-verification");

    private final boolean enabled;
    private final ObjectProvider<TurnstileService> turnstileService;
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();

    public TurnstileFilter(
            @Value("${app.turnstile.enabled:false}") boolean enabled,
            ObjectProvider<TurnstileService> turnstileService) {
        this.enabled = enabled;
        this.turnstileService = turnstileService;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !enabled
                || !"POST".equals(request.getMethod())
                || !PROTECTED_PATHS.contains(request.getRequestURI());
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        TurnstileService service = turnstileService.getIfAvailable();
        String token = request.getHeader(TOKEN_HEADER);
        boolean verified = service != null && service.verify(token, request.getRemoteAddr());
        if (verified) {
            filterChain.doFilter(request, response);
            return;
        }
        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ApiResponse<Void> body = ApiResponse.error(
                "Human verification failed. Please complete the verification challenge and try again.",
                null,
                request.getRequestURI());
        response.getWriter().write(objectMapper.writeValueAsString(body));
    }
}
