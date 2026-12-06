package com.daktariassist.clinical;

/** A rule-based finding produced by code, not by the AI model. */
public record VitalAlert(AlertLevel level, String title, String detail) {
}
