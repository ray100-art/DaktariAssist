package com.daktariassist.clinical;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;
import java.util.Locale;

/** A patient presentation as entered by the clinician. Contains no identifiers. */
public record CaseRequest(
        @NotNull(message = "Age is required")
        @Min(value = 0, message = "Age must be between 0 and 120 years")
        @Max(value = 120, message = "Age must be between 0 and 120 years")
        Integer age,

        @NotNull(message = "Sex is required")
        Sex sex,

        @NotBlank(message = "Chief complaint is required")
        @Size(max = 300, message = "Chief complaint must be at most 300 characters")
        String chiefComplaint,

        @Size(max = 100, message = "Duration must be at most 100 characters")
        String duration,

        @Size(max = 30, message = "Select at most 30 symptoms")
        List<@NotBlank @Size(max = 80) String> symptoms,

        @Valid
        Vitals vitals,

        @Size(max = 20, message = "Select at most 20 history items")
        List<@NotBlank @Size(max = 80) String> medicalHistory,

        @Size(max = 1000, message = "Additional notes must be at most 1000 characters")
        String additionalNotes,

        @NotBlank(message = "Proposed diagnosis is required")
        @Size(max = 200, message = "Proposed diagnosis must be at most 200 characters")
        String proposedDiagnosis,

        @Size(max = 500, message = "Question must be at most 500 characters")
        String clinicianQuestion
) {

    public List<String> symptomsOrEmpty() {
        return symptoms == null ? List.of() : symptoms;
    }

    public List<String> historyOrEmpty() {
        return medicalHistory == null ? List.of() : medicalHistory;
    }

    public Vitals vitalsOrEmpty() {
        return vitals == null ? Vitals.empty() : vitals;
    }

    public boolean hasSymptom(String name) {
        return containsIgnoreCase(symptomsOrEmpty(), name);
    }

    public boolean hasHistory(String name) {
        return containsIgnoreCase(historyOrEmpty(), name);
    }

    public boolean isPregnant() {
        return hasHistory("Pregnancy") || hasHistory("Pregnant");
    }

    /** Within six weeks after giving birth. */
    public boolean isPostpartum() {
        return hasHistory("Postpartum");
    }

    /** Pregnant or postpartum: obstetric early-warning charts apply instead of NEWS2. */
    public boolean isObstetric() {
        return isPregnant() || isPostpartum();
    }

    public boolean isUnderFive() {
        return age != null && age < 5;
    }

    public boolean isAdult() {
        return age != null && age >= 16;
    }

    @AssertTrue(message = "Pregnancy or the postpartum period cannot be recorded for a male patient")
    public boolean isPregnancyConsistent() {
        return sex != Sex.MALE || !isObstetric();
    }

    private static boolean containsIgnoreCase(List<String> items, String name) {
        String target = name.toLowerCase(Locale.ROOT);
        return items.stream().anyMatch(s -> s != null && s.trim().toLowerCase(Locale.ROOT).startsWith(target));
    }
}
