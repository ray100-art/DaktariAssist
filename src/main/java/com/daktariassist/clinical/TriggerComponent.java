package com.daktariassist.clinical;

/** One parameter on a trigger chart: what was measured and which band it fell in. */
public record TriggerComponent(String parameter, String value, TriggerFlag flag) {
}
