package com.daktariassist.analysis;

import com.daktariassist.clinical.CaseRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * A follow-up question about a case that has already been analysed.
 *
 * @param previousOpinion the opinion returned by /api/analyse (optional, improves context)
 * @param history         earlier follow-up turns, oldest first
 */
public record FollowupRequest(
        @NotNull(message = "The case is required") @Valid CaseRequest caseData,
        Opinion previousOpinion,
        @Size(max = 12, message = "Conversation is too long; start a new analysis") List<@Valid ChatTurn> history,
        @NotBlank(message = "Question is required")
        @Size(max = 500, message = "Question must be at most 500 characters")
        String question
) {
    public List<ChatTurn> historyOrEmpty() {
        return history == null ? List.of() : history;
    }
}
