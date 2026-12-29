package com.hotel.hotel_reservation_system.config;

import com.hotel.hotel_reservation_system.service.TurnstileService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TurnstileFilterTest {

    private final TurnstileService turnstileService = mock(TurnstileService.class);

    @SuppressWarnings("unchecked")
    private final ObjectProvider<TurnstileService> provider = mock(ObjectProvider.class);

    private TurnstileFilter filter(boolean enabled) {
        when(provider.getIfAvailable()).thenReturn(turnstileService);
        return new TurnstileFilter(enabled, provider);
    }

    private MockHttpServletResponse run(TurnstileFilter filter, String method, String path) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, path);
        request.setRemoteAddr("203.0.113.7");
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response;
    }

    @Test
    void disabledSkipsEverything() throws Exception {
        MockHttpServletResponse response = run(filter(false), "POST", "/api/v1/auth/login");

        assertThat(response.getStatus()).isEqualTo(200);
        verify(provider, never()).getIfAvailable();
        verify(turnstileService, never()).verify(any(), any());
    }

    @Test
    void nonProtectedMethodsAndPathsAreSkipped() throws Exception {
        TurnstileFilter filter = filter(true);

        assertThat(run(filter, "GET", "/api/v1/auth/login").getStatus()).isEqualTo(200);
        assertThat(run(filter, "POST", "/api/v1/rooms").getStatus()).isEqualTo(200);
        verify(turnstileService, never()).verify(any(), any());
    }

    @Test
    void rejectedTokenReturns400WithEnvelope() throws Exception {
        when(turnstileService.verify(eq(null), eq("203.0.113.7"))).thenReturn(false);

        MockHttpServletResponse response = run(filter(true), "POST", "/api/v1/auth/register");

        assertThat(response.getStatus()).isEqualTo(400);
        assertThat(response.getContentType()).contains("application/json");
        assertThat(response.getContentAsString())
                .contains("\"success\":false")
                .contains("Human verification failed")
                .contains("/api/v1/auth/register");
    }

    @Test
    void validTokenContinuesTheChain() throws Exception {
        when(turnstileService.verify(eq("good-token"), eq("203.0.113.7"))).thenReturn(true);

        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/auth/login");
        request.setRemoteAddr("203.0.113.7");
        request.addHeader("X-Turnstile-Token", "good-token");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter(true).doFilter(request, response, chain);

        assertThat(response.getStatus()).isEqualTo(200);
        assertThat(chain.getRequest()).isNotNull();
        verify(turnstileService).verify("good-token", "203.0.113.7");
    }
}
