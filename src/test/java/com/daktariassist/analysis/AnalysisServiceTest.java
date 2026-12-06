package com.daktariassist.analysis;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class AnalysisServiceTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "What dose of ceftriaxone should I give her?|true",
            "How many ml/kg of fluid?|true",
            "How much insulin per kg should I start?|true",
            "Should I do a lumbar puncture first?|false",
            "Which antibiotics are first line?|false"})
    void detectsDoseQuestions(String question, boolean expected) {
        assertThat(AnalysisService.asksForDose(question)).isEqualTo(expected);
    }
}
