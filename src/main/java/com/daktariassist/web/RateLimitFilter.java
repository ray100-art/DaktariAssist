package com.daktariassist.web;

import com.daktariassist.config.AppProperties;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.time.Clock;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Limits AI requests per client IP (fixed one-minute window) so a public deployment
 * cannot exhaust the API key. Behind a proxy that rotates its own addresses (Render's
 * Cloudflare edge), set daktari.client-ip-header to the header the proxy fills in.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 10)
public class RateLimitFilter extends OncePerRequestFilter {

    private static final long WINDOW_MS = 60_000;
    private static final int MAX_TRACKED_CLIENTS = 50_000;

    private final int limit;
    private final String clientIpHeader;
    private final Clock clock;
    private final Map<String, Window> windows = new ConcurrentHashMap<>();

    @Autowired
    public RateLimitFilter(AppProperties props) {
        this(props.requestsPerMinute(), props.clientIpHeader(), Clock.systemUTC());
    }

    RateLimitFilter(int limit, String clientIpHeader, Clock clock) {
        this.limit = limit;
        this.clientIpHeader = clientIpHeader == null ? "" : clientIpHeader;
        this.clock = clock;
    }

    /** The trusted proxy's client-IP header when configured and present, else the connection address. */
    String clientKey(HttpServletRequest request) {
        if (!clientIpHeader.isEmpty()) {
            String value = request.getHeader(clientIpHeader);
            if (value != null && !value.isBlank()) {
                String first = value.split(",", 2)[0].strip();
                if (!first.isEmpty() && first.length() <= 64) return first;
            }
        }
        return request.getRemoteAddr();
    }

    private static final class Window {
        long start;
        int count;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        return !"POST".equals(request.getMethod())
                || !(path.equals("/api/analyse") || path.equals("/api/followup") || path.equals("/api/chat"));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        long now = clock.millis();
        if (windows.size() > MAX_TRACKED_CLIENTS) {
            windows.values().removeIf(w -> now - w.start >= WINDOW_MS);
        }
        Window w = windows.computeIfAbsent(clientKey(request), k -> new Window());
        long retryAfterMs;
        synchronized (w) {
            if (now - w.start >= WINDOW_MS) {
                w.start = now;
                w.count = 0;
            }
            w.count++;
            retryAfterMs = w.count > limit ? WINDOW_MS - (now - w.start) : 0;
        }
        if (retryAfterMs > 0) {
            long seconds = Math.max(1, (retryAfterMs + 999) / 1000);
            response.setStatus(429);
            response.setHeader("Retry-After", String.valueOf(seconds));
            response.setContentType("application/problem+json");
            response.setCharacterEncoding("UTF-8");
            response.getWriter().write("{\"type\":\"about:blank\",\"title\":\"Too many requests\",\"status\":429,"
                    + "\"detail\":\"You have made " + limit + " requests in the last minute. Please wait "
                    + seconds + " seconds and try again.\"}");
            return;
        }
        chain.doFilter(request, response);
    }
}
