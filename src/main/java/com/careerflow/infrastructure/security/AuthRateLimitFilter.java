package com.careerflow.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.lang.NonNull;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fixed-window limit per client IP and endpoint for login, registration and token refresh.
 * In-memory, so the limit applies per application instance.
 */
@Component
public class AuthRateLimitFilter extends OncePerRequestFilter {

    private static final Set<String> LIMITED_PATHS = Set.of("/auth/login", "/auth/register", "/auth/refresh",
            "/auth/forgot-password", "/auth/reset-password");
    private static final int MAX_TRACKED_KEYS = 10_000;

    private final int maxRequests;
    private final long windowMs;
    private final Clock clock;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    @Autowired
    public AuthRateLimitFilter(@Value("${careerflow.rate-limit.auth.max-requests:20}") int maxRequests,
                               @Value("${careerflow.rate-limit.auth.window-seconds:60}") long windowSeconds) {
        this(maxRequests, windowSeconds, Clock.systemUTC());
    }

    AuthRateLimitFilter(int maxRequests, long windowSeconds, Clock clock) {
        this.maxRequests = maxRequests;
        this.windowMs = windowSeconds * 1000;
        this.clock = clock;
    }

    @Override
    protected boolean shouldNotFilter(@NonNull HttpServletRequest request) {
        return !"POST".equals(request.getMethod()) || !LIMITED_PATHS.contains(path(request));
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain) throws ServletException, IOException {
        long now = clock.millis();
        if (windows.size() > MAX_TRACKED_KEYS) {
            windows.values().removeIf(window -> now - window.start >= windowMs);
        }
        String key = request.getRemoteAddr() + "|" + path(request);
        Window window = windows.compute(key, (k, current) ->
                current == null || now - current.start >= windowMs ? new Window(now, 1) : current.next());
        if (window.count > maxRequests) {
            long retryAfterSeconds = Math.max(1, (window.start + windowMs - now) / 1000);
            response.setStatus(HttpStatus.TOO_MANY_REQUESTS.value());
            response.setHeader(HttpHeaders.RETRY_AFTER, String.valueOf(retryAfterSeconds));
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            response.getWriter().write("{\"status\":429,\"error\":\"Too Many Requests\","
                    + "\"message\":\"Too many attempts, try again later\",\"timestamp\":\"" + LocalDateTime.now() + "\"}");
            return;
        }
        filterChain.doFilter(request, response);
    }

    private static String path(HttpServletRequest request) {
        // Decoded and normalized by the container, so encoded variants map to the same key as MVC routing.
        return request.getServletPath();
    }

    private record Window(long start, int count) {
        Window next() {
            return new Window(start, count + 1);
        }
    }
}
