package com.daktariassist.clinical;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;

/**
 * Observations at presentation. Every value is optional; ranges reject typing
 * mistakes (e.g. 389 instead of 38.9) rather than describe what is normal.
 */
public record Vitals(
        @DecimalMin(value = "25.0", message = "Temperature must be between 25 and 45 °C")
        @DecimalMax(value = "45.0", message = "Temperature must be between 25 and 45 °C")
        Double temperatureC,

        @Min(value = 40, message = "Systolic BP must be between 40 and 300 mmHg")
        @Max(value = 300, message = "Systolic BP must be between 40 and 300 mmHg")
        Integer systolicBp,

        @Min(value = 20, message = "Diastolic BP must be between 20 and 200 mmHg")
        @Max(value = 200, message = "Diastolic BP must be between 20 and 200 mmHg")
        Integer diastolicBp,

        @Min(value = 20, message = "Heart rate must be between 20 and 250 bpm")
        @Max(value = 250, message = "Heart rate must be between 20 and 250 bpm")
        Integer heartRate,

        @Min(value = 4, message = "Respiratory rate must be between 4 and 80 breaths/min")
        @Max(value = 80, message = "Respiratory rate must be between 4 and 80 breaths/min")
        Integer respiratoryRate,

        @Min(value = 50, message = "SpO₂ must be between 50 and 100%")
        @Max(value = 100, message = "SpO₂ must be between 50 and 100%")
        Integer spo2,

        Boolean onSupplementalOxygen,

        Consciousness consciousness
) {

    public static Vitals empty() {
        return new Vitals(null, null, null, null, null, null, null, null);
    }

    public boolean oxygen() {
        return Boolean.TRUE.equals(onSupplementalOxygen);
    }

    public Consciousness consciousnessOrAlert() {
        return consciousness == null ? Consciousness.ALERT : consciousness;
    }

    @AssertTrue(message = "Diastolic BP must be lower than systolic BP")
    public boolean isBloodPressureConsistent() {
        return systolicBp == null || diastolicBp == null || diastolicBp < systolicBp;
    }

    @AssertTrue(message = "Enter both systolic and diastolic BP, or neither")
    public boolean isBloodPressureComplete() {
        return (systolicBp == null) == (diastolicBp == null);
    }
}
