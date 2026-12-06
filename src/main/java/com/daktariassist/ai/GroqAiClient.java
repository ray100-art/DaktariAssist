package com.daktariassist.ai;

import com.daktariassist.config.AiProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.http.HttpClient;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Client for Groq's OpenAI-compatible chat completions API. */
@Component
public class GroqAiClient implements AiClient {

    private static final Logger log = LoggerFactory.getLogger(GroqAiClient.class);

    private final AiProperties props;
    private final JsonMapper json;
    private final RestClient http;

    public GroqAiClient(AiProperties props, JsonMapper json) {
        this.props = props;
        this.json = json;
        HttpClient client = HttpClient.newBuilder().connectTimeout(props.timeout()).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(props.timeout());
        this.http = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public boolean isConfigured() {
        return props.configured();
    }

    @Override
    public String modelName() {
        return props.model();
    }

    @Override
    public String complete(List<ChatMessage> messages, boolean jsonMode) {
        if (!props.configured()) {
            throw new AiUnavailableException("The AI service is not configured on this server (GROQ_API_KEY is missing).");
        }
        // Optional features (JSON mode, reasoning effort) are dropped once if the API rejects the request:
        // the reply is still parsed defensively, so a plain completion works too.
        String payload = payload(messages, jsonMode, true);
        boolean simplified = false;

        // One retry for rate limits and server errors, which are usually brief on Groq
        for (int attempt = 1; ; attempt++) {
            try {
                String raw = http.post()
                        .uri(props.apiUrl())
                        .contentType(MediaType.APPLICATION_JSON)
                        .accept(MediaType.APPLICATION_JSON)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + props.apiKey())
                        .body(payload)
                        .retrieve()
                        .body(String.class);
                return extractContent(raw);
            } catch (RestClientResponseException e) {
                int status = e.getStatusCode().value();
                boolean retryable = status == 429 || status >= 500;
                log.warn("AI request failed with HTTP {} (attempt {}): {}", status, attempt, describeError(e));
                if (status == 400 && !simplified) {
                    simplified = true;
                    payload = payload(messages, jsonMode, false);
                    continue;
                }
                if (status == 404 || isModelError(e)) {
                    throw new AiUnavailableException("The configured AI model is not available. "
                            + "Ask the administrator to update GROQ_MODEL.", e);
                }
                if (retryable && attempt < 2) {
                    sleepQuietly(status == 429 ? 1500 : 500);
                    continue;
                }
                if (status == 401 || status == 403) {
                    throw new AiUnavailableException("The AI service rejected this server's API key.", e);
                }
                if (status == 429) {
                    throw new AiUnavailableException("The AI service is busy right now. Please try again in a minute.", e);
                }
                throw new AiUnavailableException("The AI service returned an error. Please try again.", e);
            } catch (ResourceAccessException e) {
                log.warn("AI request could not reach the service: {}", e.getMessage());
                throw new AiUnavailableException("The AI service did not respond in time. Please try again.", e);
            }
        }
    }

    private String payload(List<ChatMessage> messages, boolean jsonMode, boolean withOptions) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("model", props.model());
        body.put("temperature", props.temperature());
        body.put("max_tokens", props.maxTokens());
        body.put("messages", messages);
        if (withOptions && jsonMode) {
            body.put("response_format", Map.of("type", "json_object"));
        }
        if (withOptions && !props.reasoningEffort().isEmpty()) {
            body.put("reasoning_effort", props.reasoningEffort());
        }
        return json.writeValueAsString(body);
    }

    /**
     * Groq's error type, code and message, for the logs. The body can echo the model's
     * failed output (failed_generation), which may contain case details, so only these
     * fields are kept and the message is shortened.
     */
    private String describeError(RestClientResponseException e) {
        try {
            JsonNode err = json.readTree(e.getResponseBodyAsString()).path("error");
            String message = err.path("message").asString("");
            if (message.length() > 200) message = message.substring(0, 200) + "…";
            return "type=" + err.path("type").asString("") + " code=" + err.path("code").asString("") + " message=" + message;
        } catch (RuntimeException ex) {
            return "(unreadable error body)";
        }
    }

    private boolean isModelError(RestClientResponseException e) {
        String body = e.getResponseBodyAsString();
        return body.contains("model_not_found") || body.contains("model_decommissioned");
    }

    private String extractContent(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new AiUnavailableException("The AI service returned an empty reply.");
        }
        JsonNode root = json.readTree(raw);
        JsonNode content = root.path("choices").path(0).path("message").path("content");
        if (!content.isString() || content.asString().isBlank()) {
            throw new AiUnavailableException("The AI service returned an empty reply.");
        }
        return content.asString();
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ie) {
            Thread.currentThread().interrupt();
        }
    }
}
