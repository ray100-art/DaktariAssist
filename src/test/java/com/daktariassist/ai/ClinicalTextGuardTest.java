package com.daktariassist.ai;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static com.daktariassist.ai.ClinicalTextGuard.DOSE_REPLACEMENT;
import static org.assertj.core.api.Assertions.assertThat;

class ClinicalTextGuardTest {

    @ParameterizedTest
    @ValueSource(strings = {
            "Give 30 ml/kg of crystalloid.", "Start ceftriaxone 2 g IV now.", "Paracetamol 500 mg every 6 hours.",
            "Artesunate 2.4 mg/kg stat.", "Give 10-20 ml/kg bolus.", "Insulin 0.1 units/kg/hour.",
            "Give 5 mL of 10% dextrose per kg.", "A bolus of 20\u202Fml per kilogram.", "Ceftriaxone 2\u00A0g IV once daily.",
            "Insulin 0.1 units per kg per hour."})
    void removesDoses(String text) {
        String out = ClinicalTextGuard.clean(text);
        assertThat(out).contains(DOSE_REPLACEMENT);
        assertThat(out).doesNotContainPattern("\\d+(\\.\\d+)?\\s*(mg|ml|mL|g IV|units)");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "Glucose 2.4 mmol/L is low.", "Hb 7 g/dL suggests severe anaemia.", "BP 160/110 mmHg.",
            "SpO2 89% on air.", "Fever for 3 days, RR 30/min.", "MUAC 11 cm."})
    void keepsLabValuesAndObservations(String text) {
        assertThat(ClinicalTextGuard.clean(text)).isEqualTo(text);
    }

    @Test
    void normalisesUnicodeSpacesAndHyphens() {
        assertThat(ClinicalTextGuard.clean("Start IV\u2011fluids now")).isEqualTo("Start IV-fluids now");
    }

    @Test
    void stripsMarkdown() {
        assertThat(ClinicalTextGuard.clean("## Plan\n**Admit** now and give `ceftriaxone`.\n* Repeat vitals"))
                .isEqualTo("Plan\nAdmit now and give ceftriaxone.\n- Repeat vitals");
    }

    @Test
    void nullStaysNull() {
        assertThat(ClinicalTextGuard.clean(null)).isNull();
    }
}
