package com.daktariassist.web;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.atomic.AtomicLong;

import static org.assertj.core.api.Assertions.assertThat;

class RateLimitFilterTest {

    private final AtomicLong now = new AtomicLong(1_000_000);
    private final Clock clock = new Clock() {
        @Override public ZoneOffset getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(java.time.ZoneId zone) { return this; }
        @Override public Instant instant() { return Instant.ofEpochMilli(now.get()); }
    };

    private int call(RateLimitFilter filter, String ip, String path) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", path);
        req.setRemoteAddr(ip);
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(req, res, new MockFilterChain());
        return res.getStatus();
    }

    @Test
    void blocksAfterLimitAndResetsNextMinute() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(2, "", clock);
        assertThat(call(filter, "1.1.1.1", "/api/analyse")).isEqualTo(200);
        assertThat(call(filter, "1.1.1.1", "/api/followup")).isEqualTo(200);
        assertThat(call(filter, "1.1.1.1", "/api/analyse")).isEqualTo(429);
        // Other clients are unaffected
        assertThat(call(filter, "2.2.2.2", "/api/analyse")).isEqualTo(200);

        now.addAndGet(60_000);
        assertThat(call(filter, "1.1.1.1", "/api/analyse")).isEqualTo(200);
    }

    @Test
    void ignoresOtherEndpoints() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(1, "", clock);
        for (int i = 0; i < 5; i++) {
            assertThat(call(filter, "1.1.1.1", "/api/health")).isEqualTo(200);
        }
    }

    @Test
    void rejectionCarriesRetryAfter() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(1, "", clock);
        call(filter, "9.9.9.9", "/api/analyse");
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/analyse");
        req.setRemoteAddr("9.9.9.9");
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(req, res, new MockFilterChain());
        assertThat(res.getStatus()).isEqualTo(429);
        assertThat(res.getHeader("Retry-After")).isEqualTo("60");
        assertThat(res.getContentAsString()).contains("Too many requests");
    }

    @Test
    void usesTrustedClientIpHeaderWhenConfigured() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(1, "True-Client-IP", clock);
        // Same client behind two different proxy addresses
        assertThat(callVia(filter, "10.0.0.1", "41.90.1.1")).isEqualTo(200);
        assertThat(callVia(filter, "10.0.0.2", "41.90.1.1")).isEqualTo(429);
        assertThat(callVia(filter, "10.0.0.2", "41.90.2.2")).isEqualTo(200);
        // Header missing: fall back to the connection address
        assertThat(callVia(filter, "10.0.0.9", null)).isEqualTo(200);
    }

    private int callVia(RateLimitFilter filter, String proxyIp, String clientIp) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/analyse");
        req.setRemoteAddr(proxyIp);
        if (clientIp != null) req.addHeader("True-Client-IP", clientIp);
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(req, res, new MockFilterChain());
        return res.getStatus();
    }
}
