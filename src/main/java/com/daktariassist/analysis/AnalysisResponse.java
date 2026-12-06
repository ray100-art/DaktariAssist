package com.daktariassist.analysis;

import com.daktariassist.clinical.EarlyWarning;

import java.time.Instant;

/**
 * Result of an analysis. {@code earlyWarning} is always present; {@code opinion} is null
 * when the AI could not be reached, and {@code opinionError} then explains why.
 */
public record AnalysisResponse(
        EarlyWarning earlyWarning,
        Opinion opinion,
        String opinionError,
        String model,
        Instant generatedAt,
        String disclaimer
) {
    public static final String DISCLAIMER = "DaktariAssist is decision support, not a diagnosis. "
            + "It has not been clinically validated; clinical judgement rests with the treating clinician.";
}
