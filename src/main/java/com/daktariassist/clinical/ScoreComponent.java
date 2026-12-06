package com.daktariassist.clinical;

/** One NEWS2 parameter: what was measured and the points it scored. */
public record ScoreComponent(String parameter, String value, int points) {
}
