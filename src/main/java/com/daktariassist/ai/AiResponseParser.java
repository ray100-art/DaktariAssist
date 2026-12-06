package com.daktariassist.ai;

import com.daktariassist.analysis.Consistency;
import com.daktariassist.analysis.Differential;
import com.daktariassist.analysis.Opinion;
import com.daktariassist.analysis.RecommendedTest;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;

/**
 * Turns the model's reply into a validated {@link Opinion}. The model is told to return JSON,
 * but this copes with code fences, surrounding text, wrong types and over-long lists.
 */
@Component
public class AiResponseParser {

    static final int MAX_TEXT = 600;
    static final int MAX_RED_FLAGS = 6;
    static final int MAX_DIFFERENTIALS = 4;
    static final int MAX_TESTS = 6;
    static final int MAX_NEXT_STEPS = 5;

    private final JsonMapper json;

    public AiResponseParser(JsonMapper json) {
        this.json = json;
    }

    public Opinion parse(String reply) {
        String body = extractJsonObject(reply);
        JsonNode node;
        try {
            node = json.readTree(body);
        } catch (JacksonException e) {
            throw new AiUnavailableException("The AI reply could not be read. Please try again.", e);
        }
        if (!node.isObject()) {
            throw new AiUnavailableException("The AI reply could not be read. Please try again.");
        }

        Consistency consistency = Consistency.parse(text(node, "consistency"));
        String title = text(node, "consistencyTitle");
        if (title.isEmpty()) {
            title = switch (consistency) {
                case GREEN -> "Diagnosis fits the clinical picture";
                case AMBER -> "Diagnosis possible; consider alternatives";
                case RED -> "Clinical picture suggests another diagnosis";
            };
        }

        List<Differential> differentials = new ArrayList<>();
        for (JsonNode d : node.path("differentials")) {
            String name = d.isObject() ? text(d, "name") : clean(d.asString(""));
            if (!name.isEmpty()) {
                differentials.add(new Differential(name, d.isObject() ? text(d, "reason") : ""));
            }
            if (differentials.size() == MAX_DIFFERENTIALS) break;
        }

        List<RecommendedTest> tests = new ArrayList<>();
        for (JsonNode t : node.path("recommendedTests")) {
            String name = t.isObject() ? text(t, "name") : clean(t.asString(""));
            if (!name.isEmpty()) {
                tests.add(new RecommendedTest(name, t.isObject() ? text(t, "purpose") : ""));
            }
            if (tests.size() == MAX_TESTS) break;
        }

        return new Opinion(
                consistency,
                title,
                text(node, "consistencyDescription"),
                strings(node.path("redFlags"), MAX_RED_FLAGS),
                List.copyOf(differentials),
                List.copyOf(tests),
                strings(node.path("suggestedNextSteps"), MAX_NEXT_STEPS),
                text(node, "followupQuestion"),
                emptyToNull(text(node, "answerToQuestion"))
        );
    }

    /** Strips Markdown fences and any text around the outermost JSON object. */
    static String extractJsonObject(String reply) {
        if (reply == null) {
            throw new AiUnavailableException("The AI service returned an empty reply.");
        }
        int start = reply.indexOf('{');
        int end = reply.lastIndexOf('}');
        if (start < 0 || end <= start) {
            throw new AiUnavailableException("The AI reply did not contain a structured answer. Please try again.");
        }
        return reply.substring(start, end + 1);
    }

    private static List<String> strings(JsonNode array, int max) {
        List<String> out = new ArrayList<>();
        if (array.isArray()) {
            for (JsonNode item : array) {
                String s = clean(item.isString() ? item.asString() : item.isObject() ? item.path("text").asString("") : "");
                if (!s.isEmpty() && !out.contains(s)) out.add(s);
                if (out.size() == max) break;
            }
        } else if (array.isString() && !array.asString().isBlank()) {
            out.add(clean(array.asString()));
        }
        return List.copyOf(out);
    }

    private static String text(JsonNode node, String field) {
        JsonNode v = node.path(field);
        return v.isValueNode() ? clean(v.asString("")) : "";
    }

    private static String clean(String s) {
        if (s == null) return "";
        String t = ClinicalTextGuard.clean(s).replaceAll("\\s+", " ");
        if (t.equalsIgnoreCase("null") || t.equalsIgnoreCase("n/a")) return "";
        return t.length() > MAX_TEXT ? t.substring(0, MAX_TEXT - 1) + "…" : t;
    }

    private static String emptyToNull(String s) {
        return s == null || s.isEmpty() ? null : s;
    }
}
