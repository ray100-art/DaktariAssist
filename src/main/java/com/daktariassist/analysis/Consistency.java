package com.daktariassist.analysis;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** How well the proposed diagnosis fits the clinical picture. */
public enum Consistency {
    GREEN, AMBER, RED;

    @JsonValue
    public String code() {
        return name().toLowerCase();
    }

    /** Unknown or missing values fall back to AMBER ("possible, rule out others"). */
    @JsonCreator
    public static Consistency parse(String value) {
        if (value == null) return AMBER;
        return switch (value.trim().toLowerCase()) {
            case "green", "consistent" -> GREEN;
            case "red", "inconsistent" -> RED;
            default -> AMBER;
        };
    }
}
