package com.daktariassist.clinical;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static com.daktariassist.TestCases.adult;
import static com.daktariassist.TestCases.normalVitals;
import static org.assertj.core.api.Assertions.assertThat;

class EarlyWarningServiceTest {

    private final EarlyWarningService service = new EarlyWarningService();

    @ParameterizedTest
    @CsvSource({"8,3", "9,1", "11,1", "12,0", "20,0", "21,2", "24,2", "25,3"})
    void respiratoryRateBands(int rr, int points) {
        assertThat(EarlyWarningService.respiratoryRatePoints(rr)).isEqualTo(points);
    }

    @ParameterizedTest
    @CsvSource({"91,3", "92,2", "93,2", "94,1", "95,1", "96,0", "100,0"})
    void spo2Bands(int spo2, int points) {
        assertThat(EarlyWarningService.spo2Points(spo2)).isEqualTo(points);
    }

    @ParameterizedTest
    @CsvSource({"90,3", "91,2", "100,2", "101,1", "110,1", "111,0", "219,0", "220,3"})
    void systolicBands(int sbp, int points) {
        assertThat(EarlyWarningService.systolicPoints(sbp)).isEqualTo(points);
    }

    @ParameterizedTest
    @CsvSource({"40,3", "41,1", "50,1", "51,0", "90,0", "91,1", "110,1", "111,2", "130,2", "131,3"})
    void pulseBands(int hr, int points) {
        assertThat(EarlyWarningService.pulsePoints(hr)).isEqualTo(points);
    }

    @ParameterizedTest
    @CsvSource({"35.0,3", "35.1,1", "36.0,1", "36.1,0", "38.0,0", "38.1,1", "39.0,1", "39.1,2", "40.5,2"})
    void temperatureBands(double t, int points) {
        assertThat(EarlyWarningService.temperaturePoints(t)).isEqualTo(points);
    }

    @Test
    void normalAdultScoresZeroLowRisk() {
        EarlyWarning ew = service.assess(adult(normalVitals()));
        assertThat(ew.news2Score()).isZero();
        assertThat(ew.news2Risk()).isEqualTo(News2Risk.LOW);
        assertThat(ew.missing()).isEmpty();
        assertThat(ew.news2Components()).hasSize(7);
        assertThat(ew.qsofaScore()).isZero();
        assertThat(ew.alerts()).isEmpty();
    }

    @Test
    void septicPictureScoresHighAndFlagsQsofa() {
        // RR 26 (3), SpO2 93 (2), air (0), SBP 95 (2), HR 118 (2), alert (0), T 39.4 (2) = 11
        Vitals v = new Vitals(39.4, 95, 60, 118, 26, 93, false, Consciousness.ALERT);
        EarlyWarning ew = service.assess(adult(v));
        assertThat(ew.news2Score()).isEqualTo(11);
        assertThat(ew.news2Risk()).isEqualTo(News2Risk.HIGH);
        assertThat(ew.qsofaScore()).isEqualTo(2);
        assertThat(ew.qsofaPositive()).isTrue();
        assertThat(ew.alerts()).anyMatch(a -> a.title().startsWith("qSOFA"));
    }

    @Test
    void mediumBandAtFive() {
        // RR 22 (2), SpO2 95 (1), SBP 105 (1), HR 95 (1) = 5
        Vitals v = new Vitals(37.0, 105, 70, 95, 22, 95, false, Consciousness.ALERT);
        EarlyWarning ew = service.assess(adult(v));
        assertThat(ew.news2Score()).isEqualTo(5);
        assertThat(ew.news2Risk()).isEqualTo(News2Risk.MEDIUM);
    }

    @Test
    void singleParameterOfThreeIsLowMedium() {
        Vitals v = new Vitals(37.0, 120, 80, 80, 16, 91, false, Consciousness.ALERT);
        EarlyWarning ew = service.assess(adult(v));
        assertThat(ew.news2Score()).isEqualTo(3);
        assertThat(ew.news2Risk()).isEqualTo(News2Risk.LOW_MEDIUM);
    }

    @Test
    void supplementalOxygenAddsTwo() {
        Vitals v = new Vitals(37.0, 120, 80, 80, 16, 98, true, Consciousness.ALERT);
        assertThat(service.assess(adult(v)).news2Score()).isEqualTo(2);
    }

    @Test
    void confusionSymptomCountsAsNewConfusion() {
        EarlyWarning ew = service.assess(adult(normalVitals(), List.of("Confusion"), List.of()));
        assertThat(ew.news2Score()).isEqualTo(3);
        assertThat(ew.alerts()).anyMatch(a -> a.title().equals("Altered consciousness"));
    }

    @Test
    void missingObservationsMakeScoreIncomplete() {
        Vitals v = new Vitals(37.2, null, null, 88, null, null, false, Consciousness.ALERT);
        EarlyWarning ew = service.assess(adult(v));
        assertThat(ew.news2Risk()).isEqualTo(News2Risk.INCOMPLETE);
        assertThat(ew.missing()).containsExactly("Respiratory rate", "SpO₂", "Blood pressure");
    }

    @Test
    void partialScoreAlreadyHighIsNotHiddenAsIncomplete() {
        Vitals v = new Vitals(null, 85, 50, 135, 30, null, false, Consciousness.ALERT);
        EarlyWarning ew = service.assess(adult(v));
        assertThat(ew.news2Score()).isEqualTo(9);
        assertThat(ew.news2Risk()).isEqualTo(News2Risk.HIGH);
    }

    @Test
    void childrenGetNoNews2ButFastBreathingAlert() {
        CaseRequest child = new CaseRequest(3, Sex.MALE, "Cough", "2 days", List.of("Cough"),
                new Vitals(38.5, null, null, 130, 45, 95, false, Consciousness.ALERT), List.of(), null, "Pneumonia", null);
        EarlyWarning ew = service.assess(child);
        assertThat(ew.news2Risk()).isEqualTo(News2Risk.NOT_APPLICABLE);
        assertThat(ew.news2Score()).isNull();
        assertThat(ew.qsofaScore()).isNull();
        assertThat(ew.alerts()).anyMatch(a -> a.title().equals("Fast breathing for age"));
    }

    @Test
    void feverWithNeckStiffnessIsCritical() {
        Vitals v = new Vitals(39.0, 120, 80, 100, 18, 97, false, Consciousness.ALERT);
        EarlyWarning ew = service.assess(adult(v, List.of("Headache", "Neck stiffness"), List.of()));
        assertThat(ew.alerts()).first().satisfies(a -> {
            assertThat(a.level()).isEqualTo(AlertLevel.CRITICAL);
            assertThat(a.title()).isEqualTo("Fever with neck stiffness");
        });
    }

    @Test
    void hivWithCoughTriggersTbScreen() {
        EarlyWarning ew = service.assess(adult(normalVitals(), List.of("Cough"), List.of("HIV+")));
        assertThat(ew.alerts()).anyMatch(a -> a.title().equals("TB symptom screen positive"));
    }

    @Test
    void raisedBpInPregnancyIsCritical() {
        Vitals v = new Vitals(36.8, 150, 95, 88, 16, 98, false, Consciousness.ALERT);
        EarlyWarning ew = service.assess(adult(v, List.of("Headache"), List.of("Pregnancy")));
        assertThat(ew.alerts()).anyMatch(a -> a.level() == AlertLevel.CRITICAL
                && a.title().equals("Raised blood pressure in pregnancy"));
    }

    @Test
    void alertsAreSortedMostSevereFirst() {
        Vitals v = new Vitals(40.2, 85, 50, 140, 32, 86, false, Consciousness.ALERT);
        EarlyWarning ew = service.assess(adult(v, List.of("Shortness of breath"), List.of("Pregnancy")));
        List<AlertLevel> levels = ew.alerts().stream().map(VitalAlert::level).toList();
        assertThat(levels).isSortedAccordingTo(Enum::compareTo);
    }

    @Test
    void missingSpo2WithBreathlessnessPromptsMeasurement() {
        Vitals v = new Vitals(37.0, 120, 80, 80, 16, null, false, Consciousness.ALERT);
        EarlyWarning ew = service.assess(adult(v, List.of("Shortness of breath"), List.of()));
        assertThat(ew.alerts()).anyMatch(a -> a.level() == AlertLevel.INFO && a.title().equals("SpO₂ not recorded"));
    }
}
