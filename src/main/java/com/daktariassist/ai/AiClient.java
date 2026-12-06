package com.daktariassist.ai;

import java.util.List;

public interface AiClient {

    /**
     * Sends a chat completion request.
     *
     * @param jsonMode ask the model to reply with a single JSON object
     * @return the model's reply text
     * @throws AiUnavailableException if no reply could be obtained
     */
    String complete(List<ChatMessage> messages, boolean jsonMode);

    boolean isConfigured();

    String modelName();
}
