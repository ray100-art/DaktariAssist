package com.daktariassist.analysis;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * A free-text conversation that needs no case form: the clinician describes a patient in their own words
 * or asks a clinical question. Early-warning scores are not calculated, because there are no structured
 * observations to score.
 *
 * @param history earlier turns of this conversation, oldest first
 * @param message the clinician's new message
 */
public record ChatRequest(
        @Size(max = 20, message = "This conversation is too long; start a new chat") List<@Valid ChatTurn> history,
        @NotBlank(message = "Message is required")
        @Size(max = 1500, message = "Message must be at most 1500 characters")
        String message
) {
    public List<ChatTurn> historyOrEmpty() {
        return history == null ? List.of() : history;
    }
}
