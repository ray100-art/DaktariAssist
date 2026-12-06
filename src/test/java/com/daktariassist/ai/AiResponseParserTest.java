package com.daktariassist.ai;

import com.daktariassist.analysis.Consistency;
import com.daktariassist.analysis.Opinion;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class AiResponseParserTest {

    private final AiResponseParser parser = new AiResponseParser(JsonMapper.builder().build());

    @Test
    void parsesWellFormedReply() {
        Opinion o = parser.parse("""
                {"consistency":"amber","consistencyTitle":"Possible malaria","consistencyDescription":"Fever fits.",
                 "redFlags":["High fever"],
                 "differentials":[{"name":"Typhoid","reason":"Prolonged fever"},{"name":"Dengue","reason":"Travel"}],
                 "recommendedTests":[{"name":"Malaria RDT","purpose":"Confirm malaria"}],
                 "suggestedNextSteps":["Repeat vitals in 1 hour"],
                 "followupQuestion":"Any recent travel?","answerToQuestion":null}
                """);
        assertThat(o.consistency()).isEqualTo(Consistency.AMBER);
        assertThat(o.differentials()).extracting("name").containsExactly("Typhoid", "Dengue");
        assertThat(o.recommendedTests()).singleElement().satisfies(t -> assertThat(t.purpose()).isEqualTo("Confirm malaria"));
        assertThat(o.answerToQuestion()).isNull();
    }

    @Test
    void stripsFencesAndSurroundingText() {
        Opinion o = parser.parse("Here you go:\n```json\n{\"consistency\":\"GREEN\",\"consistencyTitle\":\"Fits\"}\n```\nThanks");
        assertThat(o.consistency()).isEqualTo(Consistency.GREEN);
        assertThat(o.consistencyTitle()).isEqualTo("Fits");
    }

    @Test
    void unknownRatingFallsBackToAmberWithDefaultTitle() {
        Opinion o = parser.parse("{\"consistency\":\"purple\"}");
        assertThat(o.consistency()).isEqualTo(Consistency.AMBER);
        assertThat(o.consistencyTitle()).isNotBlank();
        assertThat(o.redFlags()).isEmpty();
        assertThat(o.differentials()).isEmpty();
    }

    @Test
    void acceptsPlainStringsForTestsAndDifferentials() {
        Opinion o = parser.parse("{\"consistency\":\"red\",\"recommendedTests\":[\"FBC\",\"Blood culture\"],"
                + "\"differentials\":[\"Sepsis\"]}");
        assertThat(o.recommendedTests()).extracting("name").containsExactly("FBC", "Blood culture");
        assertThat(o.differentials()).extracting("name").containsExactly("Sepsis");
    }

    @Test
    void capsListsAndDropsDuplicatesAndBlanks() {
        Opinion o = parser.parse("{\"redFlags\":[\"a\",\"a\",\"\",\"b\",\"c\",\"d\",\"e\",\"f\",\"g\",\"h\"]}");
        assertThat(o.redFlags()).containsExactly("a", "b", "c", "d", "e", "f");
    }

    @Test
    void truncatesVeryLongText() {
        String longText = "x".repeat(5000);
        Opinion o = parser.parse("{\"consistencyDescription\":\"" + longText + "\"}");
        assertThat(o.consistencyDescription()).hasSize(AiResponseParser.MAX_TEXT).endsWith("…");
    }

    @Test
    void rejectsReplyWithoutJson() {
        assertThatThrownBy(() -> parser.parse("I cannot help with that."))
                .isInstanceOf(AiUnavailableException.class);
    }

    @Test
    void rejectsMalformedJson() {
        assertThatThrownBy(() -> parser.parse("{\"consistency\": green,}"))
                .isInstanceOf(AiUnavailableException.class);
    }
}
