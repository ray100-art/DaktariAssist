package com.daktariassist.clinical;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class ObstetricAndPaediatricRulesTest {

    private final EarlyWarningService service = new EarlyWarningService();

    private static CaseRequest woman(int age, Vitals v, List<String> symptoms, List<String> history) {
        return new CaseRequest(age, Sex.FEMALE, "Unwell", null, symptoms, v, history, null, "Malaria", null);
    }

    private static CaseRequest child(int age, Vitals v, List<String> symptoms) {
        return new CaseRequest(age, Sex.MALE, "Unwell", null, symptoms, v, List.of(), null, "Malaria", null);
    }

    private static Vitals normal() {
        return new Vitals(36.8, 115, 70, 84, 16, 98, false, Consciousness.ALERT);
    }

    // ── MEOWS bands ──────────────────────────────────────────────────

    @ParameterizedTest
    @CsvSource({"34.9,red", "35.0,yellow", "35.9,yellow", "36.0,none", "37.9,none", "38.0,red"})
    void meowsTemperature(double t, String flag) {
        assertThat(EarlyWarningService.meowsTemperature(t).code()).isEqualTo(flag);
    }

    @ParameterizedTest
    @CsvSource({"89,red", "90,yellow", "100,yellow", "101,none", "149,none", "150,yellow", "159,yellow", "160,red"})
    void meowsSystolic(int sbp, String flag) {
        assertThat(EarlyWarningService.meowsSystolic(sbp).code()).isEqualTo(flag);
    }

    @ParameterizedTest
    @CsvSource({"89,none", "90,yellow", "100,yellow", "101,red"})
    void meowsDiastolic(int dbp, String flag) {
        assertThat(EarlyWarningService.meowsDiastolic(dbp).code()).isEqualTo(flag);
    }

    @ParameterizedTest
    @CsvSource({"39,red", "40,yellow", "50,yellow", "51,none", "99,none", "100,yellow", "120,yellow", "121,red"})
    void meowsHeartRate(int hr, String flag) {
        assertThat(EarlyWarningService.meowsHeartRate(hr).code()).isEqualTo(flag);
    }

    @ParameterizedTest
    @CsvSource({"9,red", "10,none", "20,none", "21,yellow", "30,yellow", "31,red"})
    void meowsRespiratoryRate(int rr, String flag) {
        assertThat(EarlyWarningService.meowsRespiratoryRate(rr).code()).isEqualTo(flag);
    }

    @Test
    void meowsSpo2AndConsciousness() {
        assertThat(EarlyWarningService.meowsSpo2(94)).isEqualTo(TriggerFlag.RED);
        assertThat(EarlyWarningService.meowsSpo2(95)).isEqualTo(TriggerFlag.NONE);
        assertThat(EarlyWarningService.meowsConsciousness(Consciousness.VOICE)).isEqualTo(TriggerFlag.YELLOW);
        assertThat(EarlyWarningService.meowsConsciousness(Consciousness.PAIN)).isEqualTo(TriggerFlag.RED);
    }

    // ── Obstetric assessment ─────────────────────────────────────────

    @Test
    void pregnancyUsesMeowsInsteadOfNews2() {
        EarlyWarning ew = service.assess(woman(28, normal(), List.of(), List.of("Pregnancy")));
        assertThat(ew.news2Risk()).isEqualTo(News2Risk.NOT_USED_IN_PREGNANCY);
        assertThat(ew.news2Score()).isNull();
        assertThat(ew.obstetric()).isNotNull();
        assertThat(ew.obstetric().risk()).isEqualTo(ObstetricRisk.NO_TRIGGER);
        assertThat(ew.qsofaName()).isEqualTo("omqSOFA");
    }

    @Test
    void oneRedTriggers() {
        Vitals v = new Vitals(36.8, 162, 104, 84, 16, 98, false, Consciousness.ALERT);
        ObstetricWarning o = service.assess(woman(24, v, List.of("Headache"), List.of("Pregnancy"))).obstetric();
        assertThat(o.redTriggers()).isEqualTo(2);
        assertThat(o.risk()).isEqualTo(ObstetricRisk.TRIGGERED);
    }

    @Test
    void twoYellowsTrigger_oneYellowIsWatch() {
        Vitals two = new Vitals(36.8, 115, 70, 104, 24, 98, false, Consciousness.ALERT);
        Vitals one = new Vitals(36.8, 115, 70, 104, 16, 98, false, Consciousness.ALERT);
        assertThat(service.assess(woman(24, two, List.of(), List.of("Pregnancy"))).obstetric().risk())
                .isEqualTo(ObstetricRisk.TRIGGERED);
        assertThat(service.assess(woman(24, one, List.of(), List.of("Pregnancy"))).obstetric().risk())
                .isEqualTo(ObstetricRisk.WATCH);
    }

    @Test
    void teenagePregnancyStillGetsObstetricChart() {
        EarlyWarning ew = service.assess(woman(15, normal(), List.of(), List.of("Pregnancy")));
        assertThat(ew.obstetric()).isNotNull();
    }

    @Test
    void postpartumFeverAndOmqsofa() {
        Vitals v = new Vitals(38.9, 88, 50, 128, 28, 95, false, Consciousness.ALERT);
        EarlyWarning ew = service.assess(woman(30, v, List.of("Fever"), List.of("Postpartum (≤ 6 weeks)")));
        assertThat(ew.obstetric().risk()).isEqualTo(ObstetricRisk.TRIGGERED);
        assertThat(ew.qsofaScore()).isEqualTo(2);
        assertThat(ew.alerts()).extracting(VitalAlert::title).contains("omqSOFA 2 of 3", "Fever after childbirth");
    }

    @Test
    void missingObservationsWithoutTriggersAreIncomplete() {
        Vitals v = new Vitals(36.8, null, null, 84, null, null, false, Consciousness.ALERT);
        ObstetricWarning o = service.assess(woman(24, v, List.of(), List.of("Pregnancy"))).obstetric();
        assertThat(o.risk()).isEqualTo(ObstetricRisk.INCOMPLETE);
        assertThat(o.missing()).containsExactly("Blood pressure", "Respiratory rate", "SpO₂");
    }

    @Test
    void convulsionsAndBleedingInPregnancyAreCritical() {
        EarlyWarning ew = service.assess(woman(22, normal(), List.of("Convulsions", "Bleeding"), List.of("Pregnancy")));
        assertThat(ew.alerts()).extracting(VitalAlert::title)
                .contains("Convulsions in pregnancy or after birth", "Bleeding in pregnancy");
    }

    @Test
    void headacheInPregnancyWithoutBpPromptsMeasurement() {
        Vitals v = new Vitals(36.8, null, null, 84, 16, 98, false, Consciousness.ALERT);
        EarlyWarning ew = service.assess(woman(22, v, List.of("Headache"), List.of("Pregnancy")));
        assertThat(ew.alerts()).extracting(VitalAlert::title).contains("Blood pressure not recorded");
    }

    // ── IMCI ─────────────────────────────────────────────────────────

    @Test
    void imciGeneralDangerSignsAreCritical() {
        EarlyWarning ew = service.assess(child(2, normal(), List.of("Unable to drink or breastfeed", "Vomits everything")));
        assertThat(ew.alerts()).anySatisfy(a -> {
            assertThat(a.title()).isEqualTo("IMCI general danger sign");
            assertThat(a.level()).isEqualTo(AlertLevel.CRITICAL);
            assertThat(a.detail()).startsWith("Unable to drink or breastfeed, vomits everything");
        });
    }

    @Test
    void chestIndrawingAndStridor() {
        EarlyWarning ew = service.assess(child(1, normal(), List.of("Chest indrawing", "Stridor in calm child")));
        assertThat(ew.alerts()).extracting(VitalAlert::title).contains("Chest indrawing", "Stridor in a calm child");
    }

    @Test
    void dangerSignsOnlyApplyUnderFive() {
        EarlyWarning ew = service.assess(child(9, normal(), List.of("Vomits everything")));
        assertThat(ew.alerts()).extracting(VitalAlert::title).doesNotContain("IMCI general danger sign");
    }

    // ── Glucose and MUAC ─────────────────────────────────────────────

    private static Vitals withMeasures(Double glucose, Double muac) {
        return new Vitals(36.8, 115, 70, 84, 16, 98, false, Consciousness.ALERT, glucose, null, muac);
    }

    @ParameterizedTest
    @CsvSource({"2.9,Hypoglycaemia", "3.5,Low blood glucose", "12.0,Raised blood glucose", "21.0,Severe hyperglycaemia"})
    void glucoseBands(double glucose, String title) {
        EarlyWarning ew = service.assess(woman(40, withMeasures(glucose, null), List.of(), List.of()));
        assertThat(ew.alerts()).extracting(VitalAlert::title).contains(title);
    }

    @Test
    void normalGlucoseRaisesNothing() {
        assertThat(service.assess(woman(40, withMeasures(5.4, null), List.of(), List.of())).alerts()).isEmpty();
    }

    @Test
    void missingGlucoseWithConvulsionsPromptsCheck() {
        EarlyWarning ew = service.assess(woman(40, normal(), List.of("Convulsions"), List.of()));
        assertThat(ew.alerts()).extracting(VitalAlert::title).contains("Blood glucose not recorded");
    }

    @ParameterizedTest
    @CsvSource({"11.4,Severe acute malnutrition", "12.0,Moderate acute malnutrition"})
    void childMuac(double muac, String title) {
        EarlyWarning ew = service.assess(child(2, withMeasures(null, muac), List.of()));
        assertThat(ew.alerts()).extracting(VitalAlert::title).contains(title);
    }

    @Test
    void maternalMuac() {
        EarlyWarning ew = service.assess(woman(25, withMeasures(null, 22.0), List.of(), List.of("Pregnancy")));
        assertThat(ew.alerts()).extracting(VitalAlert::title).contains("Maternal undernutrition");
    }
}
