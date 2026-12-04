package com.careerflow.infrastructure.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AuthRateLimitFilterTest {

    private static final JsonSecurityErrorHandler ERRORS =
            new JsonSecurityErrorHandler(new ObjectMapper().findAndRegisterModules());

    private final Clock clock = Clock.fixed(Instant.parse("2026-01-01T00:00:00Z"), ZoneOffset.UTC);

    @Test
    void blocksRequestsAboveTheLimitPerIpAndEndpoint() throws Exception {
        AuthRateLimitFilter filter = new AuthRateLimitFilter(2, 60, clock, ERRORS);

        assertEquals(200, call(filter, "POST", "/auth/login", "10.0.0.1"));
        assertEquals(200, call(filter, "POST", "/auth/login", "10.0.0.1"));
        assertEquals(429, call(filter, "POST", "/auth/login", "10.0.0.1"));

        assertEquals(200, call(filter, "POST", "/auth/login", "10.0.0.2"));
        assertEquals(200, call(filter, "POST", "/auth/register", "10.0.0.1"));
        assertEquals(200, call(filter, "GET", "/challenges", "10.0.0.1"));
    }

    @Test
    void resetsAfterTheWindow() throws Exception {
        AuthRateLimitFilter first = new AuthRateLimitFilter(1, 60, clock, ERRORS);
        assertEquals(200, call(first, "POST", "/auth/login", "10.0.0.1"));
        assertEquals(429, call(first, "POST", "/auth/login", "10.0.0.1"));

        AuthRateLimitFilter expired = new AuthRateLimitFilter(1, 0, clock, ERRORS);
        assertEquals(200, call(expired, "POST", "/auth/login", "10.0.0.1"));
        assertEquals(200, call(expired, "POST", "/auth/login", "10.0.0.1"));
    }

    private static int call(AuthRateLimitFilter filter, String method, String path, String ip) throws Exception {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/api/v1" + path);
        request.setContextPath("/api/v1");
        request.setServletPath(path);
        request.setRemoteAddr(ip);
        MockHttpServletResponse response = new MockHttpServletResponse();
        filter.doFilter(request, response, new MockFilterChain());
        return response.getStatus();
    }
}
