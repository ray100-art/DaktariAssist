package com.daktariassist.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Settings for the OpenAI-compatible chat API (Groq by default).
 * The app starts without a key; analyses then return the rule-based checks only.
 */
@ConfigurationProperties(prefix = "daktari.ai")
public record AiProperties(
        String apiKey,
        String apiUrl,
        String model,
        Double temperature,
        Integer maxTokens,
        Duration timeout
) {
    public AiProperties {
        apiUrl = blankTo(apiUrl, "https://api.groq.com/openai/v1/chat/completions");
        model = blankTo(model, "llama-3.3-70b-versatile");
        temperature = temperature == null ? 0.2 : temperature;
        maxTokens = maxTokens == null ? 1400 : maxTokens;
        timeout = timeout == null ? Duration.ofSeconds(30) : timeout;
    }

    public boolean configured() {
        return apiKey != null && !apiKey.isBlank();
    }

    private static String blankTo(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }
}
