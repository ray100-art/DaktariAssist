package com.daktariassist.ai;

/** The AI service is not configured, unreachable, rate-limited or returned an unusable answer. */
public class AiUnavailableException extends RuntimeException {

    public AiUnavailableException(String message) {
        super(message);
    }

    public AiUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
