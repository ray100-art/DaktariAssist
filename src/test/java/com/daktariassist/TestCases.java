package com.daktariassist;

import com.daktariassist.clinical.CaseRequest;
import com.daktariassist.clinical.Consciousness;
import com.daktariassist.clinical.Sex;
import com.daktariassist.clinical.Vitals;

import java.util.List;

/** Builders for test cases. */
public final class TestCases {

    private TestCases() {
    }

    public static Vitals normalVitals() {
        return new Vitals(37.0, 120, 80, 80, 16, 98, false, Consciousness.ALERT);
    }

    public static CaseRequest adult(Vitals vitals, List<String> symptoms, List<String> history) {
        return new CaseRequest(34, Sex.FEMALE, "Fever for 3 days", "3 days", symptoms, vitals, history,
                null, "Malaria", null);
    }

    public static CaseRequest adult(Vitals vitals) {
        return adult(vitals, List.of(), List.of());
    }
}
