package com.daktariassist.clinical;

import com.fasterxml.jackson.annotation.JsonValue;

public enum AlertLevel {
    CRITICAL, WARNING, INFO;

    @JsonValue
    public String code() {
        return name().toLowerCase();
    }
}
