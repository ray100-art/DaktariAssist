package com.daktariassist.clinical;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

public enum Sex {
    MALE("Male"),
    FEMALE("Female");

    private final String label;

    Sex(String label) {
        this.label = label;
    }

    @JsonValue
    public String label() {
        return label;
    }

    /** Accepts "Male", "male", "M" and so on. */
    @JsonCreator
    public static Sex from(String value) {
        if (value == null) {
            return null;
        }
        return switch (value.trim().toLowerCase()) {
            case "male", "m" -> MALE;
            case "female", "f" -> FEMALE;
            default -> throw new IllegalArgumentException("Sex must be Male or Female.");
        };
    }
}
