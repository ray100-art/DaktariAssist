package com.daktariassist.ai;

import java.util.regex.Pattern;

/**
 * Last line of defence on AI text shown to clinicians. The prompt forbids doses and Markdown,
 * but models do not always comply, so doses are replaced with a pointer to the national
 * guideline and Markdown markers are removed. Lab values (mmol/L, g/dL, mmHg) are left alone.
 */
public final class ClinicalTextGuard {

    static final String DOSE_REPLACEMENT = "[dose: see Kenya MoH guideline]";

    private static final String NUM = "\\d+(?:[.,]\\d+)?";
    private static final String UNIT = "(?:mg|mcg|µg|micrograms?|ml|mL|IU|units?|g(?=\\s*(?:/\\s*kg|IV|IM|PO|stat\\b|once\\b|daily\\b)))";
    private static final String PER = "(?:\\s*(?:/|per)\\s*(?:kilograms?|kg|m2|m²|day|dose|hours?|hr|h|minutes?|min)\\b)*";
    private static final String FREQ = "(?:\\s*(?:once|twice|daily|bd|tds|qds|od|stat|every\\s+\\d+\\s*(?:h|hours?)))?";

    /** A number (or range) followed by a dosing unit, e.g. "500 mg", "20 ml/kg", "1-2 g IV". */
    private static final Pattern DOSE = Pattern.compile(
            "\\b" + NUM + "(?:\\s*(?:-|–|to)\\s*" + NUM + ")?\\s*" + UNIT + "(?![a-zA-Z])" + PER + FREQ,
            Pattern.CASE_INSENSITIVE);

    private static final Pattern BOLD = Pattern.compile("(\\*\\*|__)(.+?)\\1");
    private static final Pattern HEADING = Pattern.compile("(?m)^\\s{0,3}#{1,6}\\s+");
    private static final Pattern STRAY = Pattern.compile("[*`]+");

    private ClinicalTextGuard() {
    }

    public static String clean(String text) {
        if (text == null) return null;
        // Models often use narrow or non-breaking spaces and hyphens (U+202F, U+00A0, U+2011),
        // which regex whitespace classes would otherwise miss
        String out = text.replaceAll("[\u00A0\u2007\u2009\u202F]", " ").replace('\u2011', '-');
        out = DOSE.matcher(out).replaceAll(DOSE_REPLACEMENT);
        out = BOLD.matcher(out).replaceAll("$2");
        out = HEADING.matcher(out).replaceAll("");
        // Keep "* " list bullets readable as "- ", drop any other asterisks or backticks
        out = out.replaceAll("(?m)^\\s*\\*\\s+", "- ");
        out = STRAY.matcher(out).replaceAll("");
        // Collapse repeated replacements such as "[dose…] [dose…]"
        out = out.replace(DOSE_REPLACEMENT + " " + DOSE_REPLACEMENT, DOSE_REPLACEMENT);
        return out.replaceAll("[ \\t]{2,}", " ").strip();
    }
}
