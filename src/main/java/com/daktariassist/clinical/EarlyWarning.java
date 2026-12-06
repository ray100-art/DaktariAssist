package com.daktariassist.clinical;

import java.util.List;

/**
 * Deterministic early-warning assessment calculated from the vitals.
 *
 * @param news2Score      total NEWS2 score, or the partial score when observations are missing
 * @param news2Risk       risk band (INCOMPLETE when any physiological parameter is missing)
 * @param news2Label      human-readable risk band
 * @param news2Guidance   suggested clinical response for the band
 * @param news2Components per-parameter breakdown
 * @param missing         observations needed for a complete score
 * @param obstetric       MEOWS chart when the patient is pregnant or postpartum, otherwise null
 * @param qsofaName       "qSOFA", or "omqSOFA" (obstetrically modified) in pregnancy
 * @param qsofaScore      quick SOFA score (0–3), or null for children
 * @param qsofaPositive   true when the score is 2 or more
 * @param alerts          rule-based red flags, most severe first
 */
public record EarlyWarning(
        Integer news2Score,
        News2Risk news2Risk,
        String news2Label,
        String news2Guidance,
        List<ScoreComponent> news2Components,
        List<String> missing,
        ObstetricWarning obstetric,
        String qsofaName,
        Integer qsofaScore,
        boolean qsofaPositive,
        List<VitalAlert> alerts
) {
}
