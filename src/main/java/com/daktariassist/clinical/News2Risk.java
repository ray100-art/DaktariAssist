package com.daktariassist.clinical;

import com.fasterxml.jackson.annotation.JsonValue;

public enum News2Risk {
    LOW("Low", "Continue routine monitoring; reassess if the condition changes."),
    LOW_MEDIUM("Low–medium", "A single parameter scored 3: arrange an urgent review by a clinician."),
    MEDIUM("Medium", "Urgent review by a clinician competent in acute illness; monitor at least hourly."),
    HIGH("High", "Emergency response: immediate senior or critical-care review, continuous monitoring, "
            + "and consider referral to a higher level of care."),
    INCOMPLETE("Incomplete", "Record all observations to calculate a full NEWS2 score."),
    NOT_APPLICABLE("Not applicable", "NEWS2 is validated for adults aged 16 and over. "
            + "Use a paediatric early-warning tool for children."),
    NOT_USED_IN_PREGNANCY("Not used in pregnancy", "NEWS2 is not validated in pregnancy or the six weeks "
            + "after birth. The obstetric early-warning chart (MEOWS) is used instead.");

    private final String label;
    private final String guidance;

    News2Risk(String label, String guidance) {
        this.label = label;
        this.guidance = guidance;
    }

    @JsonValue
    public String code() {
        return name().toLowerCase();
    }

    public String label() {
        return label;
    }

    public String guidance() {
        return guidance;
    }
}
