package com.daktariassist.clinical;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonValue;

/** ACVPU scale used by NEWS2. Anything other than ALERT scores 3. */
public enum Consciousness {
    ALERT("Alert"),
    NEW_CONFUSION("New confusion"),
    VOICE("Responds to voice"),
    PAIN("Responds to pain"),
    UNRESPONSIVE("Unresponsive");

    private final String label;

    Consciousness(String label) {
        this.label = label;
    }

    @JsonValue
    public String code() {
        return name().toLowerCase();
    }

    public String label() {
        return label;
    }

    public boolean isAltered() {
        return this != ALERT;
    }

    @JsonCreator
    public static Consciousness from(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String v = value.trim().toUpperCase().replace(' ', '_').replace('-', '_');
        return switch (v) {
            case "A", "ALERT" -> ALERT;
            case "C", "CONFUSION", "NEW_CONFUSION" -> NEW_CONFUSION;
            case "V", "VOICE" -> VOICE;
            case "P", "PAIN" -> PAIN;
            case "U", "UNRESPONSIVE" -> UNRESPONSIVE;
            default -> throw new IllegalArgumentException("Unknown level of consciousness: " + value);
        };
    }
}
