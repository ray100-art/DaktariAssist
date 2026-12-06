package com.daktariassist.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

/**
 * @param allowedOrigins extra origins allowed to call the API (the bundled UI is same-origin and needs none)
 * @param requestsPerMinute AI requests allowed per client IP per minute
 */
@ConfigurationProperties(prefix = "daktari")
public record AppProperties(List<String> allowedOrigins, Integer requestsPerMinute) {
    public AppProperties {
        allowedOrigins = allowedOrigins == null ? List.of() : allowedOrigins.stream()
                .map(String::trim).filter(s -> !s.isEmpty()).toList();
        requestsPerMinute = requestsPerMinute == null ? 10 : requestsPerMinute;
    }
}
