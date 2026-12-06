package com.daktariassist.analysis;

import java.util.List;

/** The AI model's second opinion, already validated and size-limited. */
public record Opinion(
        Consistency consistency,
        String consistencyTitle,
        String consistencyDescription,
        List<String> redFlags,
        List<Differential> differentials,
        List<RecommendedTest> recommendedTests,
        List<String> suggestedNextSteps,
        String followupQuestion,
        String answerToQuestion
) {
}
