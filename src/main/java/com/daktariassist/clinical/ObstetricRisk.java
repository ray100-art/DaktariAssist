package com.daktariassist.clinical;

import com.fasterxml.jackson.annotation.JsonValue;

public enum ObstetricRisk {
    TRIGGERED("Triggered", "One red or two yellow parameters: urgent review by a clinician competent in "
            + "obstetric care, with repeat observations at least every 30 minutes."),
    WATCH("One yellow parameter", "Repeat the observations within the hour and inform the clinician in charge "
            + "if anything worsens."),
    NO_TRIGGER("No triggers", "Continue routine maternal observations."),
    INCOMPLETE("Incomplete", "No triggers in the observations recorded. Record all parameters to complete the chart.");

    private final String label;
    private final String guidance;

    ObstetricRisk(String label, String guidance) {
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
