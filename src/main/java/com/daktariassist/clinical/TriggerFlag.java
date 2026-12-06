package com.daktariassist.clinical;

import com.fasterxml.jackson.annotation.JsonValue;

/** Colour band of one parameter on a trigger chart such as MEOWS. */
public enum TriggerFlag {
    RED, YELLOW, NONE;

    @JsonValue
    public String code() {
        return name().toLowerCase();
    }
}
