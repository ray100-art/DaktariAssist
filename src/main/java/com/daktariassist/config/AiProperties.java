package com.daktariassist.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Settings for the OpenAI-compatible chat API (Groq by default).
 * The app starts without a key; analyses then return the rule-based checks only.
 *
 * @param reasoningEffort sent as reasoning_effort for reasoning models (low, medium, high); empty to omit
 */
@ConfigurationProperties(prefix = "daktari.ai")
public record AiProperties(
        String apiKey,
        String apiUrl,
        String model,
        Double temperature,
        Integer maxTokens,
        Duration timeout,
        String reasoningEffort
) {
    public AiProperties {
        apiUrl = blankTo(apiUrl, "https://api.groq.com/openai/v1/chat/completions");
        model = blankTo(model, "openai/gpt-oss-120b");
        temperature = temperature == null ? 0.2 : temperature;
        // Reasoning models spend part of this budget thinking before they answer
        maxTokens = maxTokens == null ? 4000 : maxTokens;
        timeout = timeout == null ? Duration.ofSeconds(45) : timeout;
        reasoningEffort = reasoningEffort == null ? "" : reasoningEffort.trim();
    }

    public boolean configured() {
        return apiKey != null && !apiKey.isBlank();
    }

    private static String blankTo(String value, String fallback) {
        return value == null || value.isBlank() ? fallback : value.trim();
    }
}
