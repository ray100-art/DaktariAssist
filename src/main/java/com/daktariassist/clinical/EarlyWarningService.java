package com.daktariassist.clinical;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Calculates NEWS2 (Royal College of Physicians, 2017) and qSOFA for adults, MEOWS and omqSOFA in
 * pregnancy and the six weeks after birth, and red-flag rules including the WHO IMCI danger signs.
 * Everything here is deterministic, so these warnings appear even if the AI service is down.
 */
@Service
public class EarlyWarningService {

    public EarlyWarning assess(CaseRequest request) {
        Vitals v = request.vitalsOrEmpty();
        Consciousness level = effectiveConsciousness(request, v);
        List<VitalAlert> alerts = new ArrayList<>(redFlagRules(request, v));

        if (request.isObstetric()) {
            ObstetricWarning meows = meows(v, level);
            // Obstetrically modified qSOFA (SOMANZ 2017): RR >= 25, systolic BP <= 90, altered mentation
            int omq = 0;
            if (v.respiratoryRate() != null && v.respiratoryRate() >= 25) omq++;
            if (v.systolicBp() != null && v.systolicBp() <= 90) omq++;
            if (level.isAltered()) omq++;
            if (omq >= 2) {
                alerts.add(crit("omqSOFA " + omq + " of 3",
                        "If infection is suspected, an obstetrically modified qSOFA of 2 or more signals possible "
                                + "maternal sepsis: assess urgently, take cultures and escalate early."));
            }
            alerts.sort(Comparator.comparing(VitalAlert::level));
            News2Risk none = News2Risk.NOT_USED_IN_PREGNANCY;
            return new EarlyWarning(null, none, none.label(), none.guidance(), List.of(), meows.missing(),
                    meows, "omqSOFA", omq, omq >= 2, alerts);
        }

        if (!request.isAdult()) {
            alerts.sort(Comparator.comparing(VitalAlert::level));
            return new EarlyWarning(null, News2Risk.NOT_APPLICABLE, News2Risk.NOT_APPLICABLE.label(),
                    News2Risk.NOT_APPLICABLE.guidance(), List.of(), List.of(), null, null, null, false, alerts);
        }

        List<ScoreComponent> components = new ArrayList<>();
        List<String> missing = new ArrayList<>();

        if (v.respiratoryRate() != null) {
            components.add(new ScoreComponent("Respiratory rate", v.respiratoryRate() + " /min",
                    respiratoryRatePoints(v.respiratoryRate())));
        } else {
            missing.add("Respiratory rate");
        }
        if (v.spo2() != null) {
            components.add(new ScoreComponent("SpO₂ (scale 1)", v.spo2() + "%", spo2Points(v.spo2())));
        } else {
            missing.add("SpO₂");
        }
        components.add(new ScoreComponent("Air or oxygen", v.oxygen() ? "Oxygen" : "Air", v.oxygen() ? 2 : 0));
        if (v.systolicBp() != null) {
            components.add(new ScoreComponent("Systolic BP", v.systolicBp() + " mmHg", systolicPoints(v.systolicBp())));
        } else {
            missing.add("Blood pressure");
        }
        if (v.heartRate() != null) {
            components.add(new ScoreComponent("Pulse", v.heartRate() + " bpm", pulsePoints(v.heartRate())));
        } else {
            missing.add("Heart rate");
        }
        components.add(new ScoreComponent("Consciousness", level.label(), level.isAltered() ? 3 : 0));
        if (v.temperatureC() != null) {
            components.add(new ScoreComponent("Temperature", v.temperatureC() + " °C",
                    temperaturePoints(v.temperatureC())));
        } else {
            missing.add("Temperature");
        }

        int total = components.stream().mapToInt(ScoreComponent::points).sum();
        boolean anyThree = components.stream().anyMatch(c -> c.points() == 3);
        News2Risk risk = missing.isEmpty() ? band(total, anyThree) : News2Risk.INCOMPLETE;
        // A partial score that already reaches a risk band is reported as that band, whatever is missing
        if (!missing.isEmpty() && (total >= 5 || anyThree)) {
            risk = band(total, anyThree);
        }

        int qsofa = 0;
        if (v.respiratoryRate() != null && v.respiratoryRate() >= 22) qsofa++;
        if (v.systolicBp() != null && v.systolicBp() <= 100) qsofa++;
        if (level.isAltered()) qsofa++;

        if (qsofa >= 2) {
            alerts.add(new VitalAlert(AlertLevel.CRITICAL, "qSOFA " + qsofa + " of 3",
                    "If infection is suspected, qSOFA ≥ 2 signals a high risk of poor outcome: "
                            + "assess for sepsis, check lactate if available, and escalate early."));
        }
        alerts.sort(Comparator.comparing(VitalAlert::level));

        return new EarlyWarning(total, risk, risk.label(), risk.guidance(), components, missing,
                null, "qSOFA", qsofa, qsofa >= 2, alerts);
    }

    // ── NEWS2 scoring tables ──────────────────────────────────────────────

    static int respiratoryRatePoints(int rr) {
        if (rr <= 8) return 3;
        if (rr <= 11) return 1;
        if (rr <= 20) return 0;
        if (rr <= 24) return 2;
        return 3;
    }

    static int spo2Points(int spo2) {
        if (spo2 <= 91) return 3;
        if (spo2 <= 93) return 2;
        if (spo2 <= 95) return 1;
        return 0;
    }

    static int systolicPoints(int sbp) {
        if (sbp <= 90) return 3;
        if (sbp <= 100) return 2;
        if (sbp <= 110) return 1;
        if (sbp <= 219) return 0;
        return 3;
    }

    static int pulsePoints(int hr) {
        if (hr <= 40) return 3;
        if (hr <= 50) return 1;
        if (hr <= 90) return 0;
        if (hr <= 110) return 1;
        if (hr <= 130) return 2;
        return 3;
    }

    static int temperaturePoints(double t) {
        // NEWS2 bands use one decimal place: ≤35.0, 35.1–36.0, 36.1–38.0, 38.1–39.0, ≥39.1
        double r = Math.round(t * 10) / 10.0;
        if (r <= 35.0) return 3;
        if (r <= 36.0) return 1;
        if (r <= 38.0) return 0;
        if (r <= 39.0) return 1;
        return 2;
    }

    // ── MEOWS (CEMACH 2007; Singh et al., Anaesthesia 2012) ─────────────────

    static ObstetricWarning meows(Vitals v, Consciousness level) {
        List<TriggerComponent> components = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        if (v.temperatureC() != null) {
            components.add(new TriggerComponent("Temperature", v.temperatureC() + " °C", meowsTemperature(v.temperatureC())));
        } else {
            missing.add("Temperature");
        }
        if (v.systolicBp() != null) {
            components.add(new TriggerComponent("Systolic BP", v.systolicBp() + " mmHg", meowsSystolic(v.systolicBp())));
            components.add(new TriggerComponent("Diastolic BP", v.diastolicBp() + " mmHg", meowsDiastolic(v.diastolicBp())));
        } else {
            missing.add("Blood pressure");
        }
        if (v.heartRate() != null) {
            components.add(new TriggerComponent("Heart rate", v.heartRate() + " bpm", meowsHeartRate(v.heartRate())));
        } else {
            missing.add("Heart rate");
        }
        if (v.respiratoryRate() != null) {
            components.add(new TriggerComponent("Respiratory rate", v.respiratoryRate() + " /min",
                    meowsRespiratoryRate(v.respiratoryRate())));
        } else {
            missing.add("Respiratory rate");
        }
        if (v.spo2() != null) {
            components.add(new TriggerComponent("SpO₂", v.spo2() + "%", meowsSpo2(v.spo2())));
        } else {
            missing.add("SpO₂");
        }
        components.add(new TriggerComponent("Consciousness", level.label(), meowsConsciousness(level)));

        int red = (int) components.stream().filter(c -> c.flag() == TriggerFlag.RED).count();
        int yellow = (int) components.stream().filter(c -> c.flag() == TriggerFlag.YELLOW).count();
        ObstetricRisk risk;
        if (red >= 1 || yellow >= 2) risk = ObstetricRisk.TRIGGERED;
        else if (yellow == 1) risk = ObstetricRisk.WATCH;
        else if (!missing.isEmpty()) risk = ObstetricRisk.INCOMPLETE;
        else risk = ObstetricRisk.NO_TRIGGER;
        return new ObstetricWarning(red, yellow, risk, risk.label(), risk.guidance(), components, missing);
    }

    static TriggerFlag meowsTemperature(double t) {
        double r = Math.round(t * 10) / 10.0;
        if (r < 35.0 || r >= 38.0) return TriggerFlag.RED;
        if (r < 36.0) return TriggerFlag.YELLOW;
        return TriggerFlag.NONE;
    }

    static TriggerFlag meowsSystolic(int sbp) {
        if (sbp < 90 || sbp >= 160) return TriggerFlag.RED;
        if (sbp <= 100 || sbp >= 150) return TriggerFlag.YELLOW;
        return TriggerFlag.NONE;
    }

    static TriggerFlag meowsDiastolic(int dbp) {
        if (dbp > 100) return TriggerFlag.RED;
        if (dbp >= 90) return TriggerFlag.YELLOW;
        return TriggerFlag.NONE;
    }

    static TriggerFlag meowsHeartRate(int hr) {
        if (hr < 40 || hr > 120) return TriggerFlag.RED;
        if (hr <= 50 || hr >= 100) return TriggerFlag.YELLOW;
        return TriggerFlag.NONE;
    }

    static TriggerFlag meowsRespiratoryRate(int rr) {
        if (rr < 10 || rr > 30) return TriggerFlag.RED;
        if (rr >= 21) return TriggerFlag.YELLOW;
        return TriggerFlag.NONE;
    }

    static TriggerFlag meowsSpo2(int spo2) {
        return spo2 < 95 ? TriggerFlag.RED : TriggerFlag.NONE;
    }

    /** Responds only to pain or unresponsive is red; voice or new confusion is yellow. */
    static TriggerFlag meowsConsciousness(Consciousness level) {
        return switch (level) {
            case PAIN, UNRESPONSIVE -> TriggerFlag.RED;
            case VOICE, NEW_CONFUSION -> TriggerFlag.YELLOW;
            case ALERT -> TriggerFlag.NONE;
        };
    }

    static News2Risk band(int total, boolean anySingleThree) {
        if (total >= 7) return News2Risk.HIGH;
        if (total >= 5) return News2Risk.MEDIUM;
        if (anySingleThree) return News2Risk.LOW_MEDIUM;
        return News2Risk.LOW;
    }

    /** A "Confusion" symptom counts as new confusion even if the ACVPU field was left as Alert. */
    private static Consciousness effectiveConsciousness(CaseRequest request, Vitals v) {
        Consciousness level = v.consciousnessOrAlert();
        if (level == Consciousness.ALERT && request.hasSymptom("Confusion")) {
            return Consciousness.NEW_CONFUSION;
        }
        return level;
    }

    // ── Red-flag rules ────────────────────────────────────────────────────

    private List<VitalAlert> redFlagRules(CaseRequest r, Vitals v) {
        List<VitalAlert> out = new ArrayList<>();
        boolean adult = r.isAdult();
        boolean fever = (v.temperatureC() != null && v.temperatureC() >= 38.0) || r.hasSymptom("Fever");

        if (v.spo2() != null) {
            if (v.spo2() < 90) {
                out.add(crit("Severe hypoxaemia", "SpO₂ " + v.spo2() + "%: give oxygen and assess airway and breathing now."));
            } else if (v.spo2() <= 93 && !v.oxygen()) {
                out.add(warn("Low oxygen saturation", "SpO₂ " + v.spo2() + "% on air."));
            }
        } else if (r.hasSymptom("Shortness of breath") || r.hasSymptom("Chest pain")) {
            out.add(info("SpO₂ not recorded", "Measure oxygen saturation for any patient with breathing difficulty or chest pain."));
        }

        if (v.systolicBp() != null) {
            if (v.systolicBp() < 90) {
                out.add(crit("Hypotension", "Systolic BP " + v.systolicBp() + " mmHg: assess for shock."));
            } else if (r.isPregnant() && (v.systolicBp() >= 140 || (v.diastolicBp() != null && v.diastolicBp() >= 90))) {
                out.add(crit("Raised blood pressure in pregnancy",
                        bp(v) + ": assess for pre-eclampsia (urine protein, headache, visual symptoms)."));
            } else if (v.systolicBp() >= 180 || (v.diastolicBp() != null && v.diastolicBp() >= 120)) {
                out.add(warn("Severely raised blood pressure", bp(v) + ": look for signs of end-organ damage."));
            }
        }

        if (v.temperatureC() != null) {
            if (v.temperatureC() >= 40.0) {
                out.add(crit("Hyperpyrexia", "Temperature " + v.temperatureC() + " °C."));
            } else if (v.temperatureC() <= 35.0) {
                out.add(crit("Hypothermia", "Temperature " + v.temperatureC() + " °C."));
            }
        }

        if (adult) {
            if (v.heartRate() != null) {
                if (v.heartRate() > 130) out.add(crit("Marked tachycardia", "Heart rate " + v.heartRate() + " bpm."));
                else if (v.heartRate() < 40) out.add(crit("Marked bradycardia", "Heart rate " + v.heartRate() + " bpm."));
            }
            if (v.respiratoryRate() != null) {
                if (v.respiratoryRate() >= 30) out.add(crit("Severe tachypnoea", "Respiratory rate " + v.respiratoryRate() + "/min."));
                else if (v.respiratoryRate() <= 8) out.add(crit("Bradypnoea", "Respiratory rate " + v.respiratoryRate() + "/min."));
            }
        } else if (v.respiratoryRate() != null && r.age() != null && r.age() < 5) {
            // WHO IMCI fast-breathing thresholds (age in whole years, so under-1s use the 2–12 month cut-off)
            int threshold = r.age() < 1 ? 50 : 40;
            if (v.respiratoryRate() >= threshold) {
                out.add(warn("Fast breathing for age",
                        "Respiratory rate " + v.respiratoryRate() + "/min meets the WHO IMCI threshold (≥ "
                                + threshold + ") for a child of this age; consider pneumonia."));
            }
        }

        Consciousness level = effectiveConsciousness(r, v);
        if (level.isAltered()) {
            out.add(crit("Altered consciousness", level.label() + ": check glucose, airway and look for a cause."));
        }

        if (fever && r.hasSymptom("Neck stiffness")) {
            out.add(crit("Fever with neck stiffness",
                    "Consider bacterial meningitis or cerebral malaria; do not delay treatment for tests."));
        }
        if (fever && r.isPregnant()) {
            out.add(warn("Fever in pregnancy", "Test for malaria urgently and assess maternal and fetal wellbeing."));
        }
        if (fever && r.hasHistory("Sickle cell")) {
            out.add(warn("Fever in sickle cell disease", "High risk of serious bacterial infection and crisis."));
        }
        if (r.hasHistory("HIV") && (r.hasSymptom("Cough") || fever || r.hasSymptom("Night sweats")
                || r.hasSymptom("Weight loss"))) {
            out.add(warn("TB symptom screen positive",
                    "A person living with HIV with cough, fever, night sweats or weight loss should be "
                            + "investigated for TB (e.g. GeneXpert)."));
        }
        if (r.hasSymptom("Jaundice") && fever) {
            out.add(warn("Fever with jaundice", "Consider severe malaria, hepatitis, leptospirosis or cholangitis."));
        }

        if (r.isObstetric()) {
            if (r.hasSymptom("Convulsions")) {
                out.add(crit("Convulsions in pregnancy or after birth",
                        "Treat as eclampsia until proven otherwise: protect the airway and follow the national eclampsia protocol."));
            }
            if (r.hasSymptom("Bleeding")) {
                out.add(crit(r.isPregnant() ? "Bleeding in pregnancy" : "Bleeding after birth",
                        "Assess blood loss and haemodynamic status now; consider placental causes or postpartum haemorrhage."));
            }
            if (r.hasSymptom("Headache") && v.systolicBp() == null) {
                out.add(warn("Blood pressure not recorded", "Headache in pregnancy or after birth can be pre-eclampsia: measure BP and check urine protein."));
            }
            if (fever && r.isPostpartum()) {
                out.add(warn("Fever after childbirth", "Consider puerperal sepsis, endometritis, mastitis, urinary infection and malaria."));
            }
        }

        if (r.isUnderFive()) {
            List<String> danger = new ArrayList<>();
            if (r.hasSymptom("Unable to drink")) danger.add("unable to drink or breastfeed");
            if (r.hasSymptom("Vomits everything")) danger.add("vomits everything");
            if (r.hasSymptom("Convulsions")) danger.add("convulsions");
            if (r.hasSymptom("Lethargic") || level != Consciousness.ALERT) danger.add("lethargic or unconscious");
            if (!danger.isEmpty()) {
                out.add(crit("IMCI general danger sign",
                        capitalise(String.join(", ", danger)) + ": very severe disease. Give pre-referral treatment "
                                + "and refer urgently, as in the IMCI chart booklet."));
            }
            if (r.hasSymptom("Stridor")) {
                out.add(crit("Stridor in a calm child", "A sign of severe pneumonia or very severe disease: refer urgently."));
            }
            if (r.hasSymptom("Chest indrawing")) {
                out.add(warn("Chest indrawing", "Classify as pneumonia (IMCI 2014); severe pneumonia if there is any danger "
                        + "sign or SpO₂ below 90%."));
            }
        }

        Double glucose = v.bloodGlucoseMmol();
        if (glucose != null) {
            if (glucose < 3.0) {
                out.add(crit("Hypoglycaemia", "Blood glucose " + glucose + " mmol/L: give glucose now, recheck, and look for a "
                        + "cause such as sepsis, severe malaria or medication."));
            } else if (glucose < 3.9) {
                out.add(warn("Low blood glucose", "Blood glucose " + glucose + " mmol/L: treat if symptomatic and recheck."));
            } else if (glucose >= 20.0) {
                out.add(crit("Severe hyperglycaemia", "Blood glucose " + glucose + " mmol/L: check ketones and hydration; "
                        + "consider DKA or a hyperosmolar state."));
            } else if (glucose >= 11.1) {
                out.add(warn("Raised blood glucose", "Blood glucose " + glucose + " mmol/L: "
                        + (r.hasHistory("Diabetes") ? "poorly controlled diabetes; look for infection or a missed treatment."
                                                    : "with symptoms this suggests diabetes; confirm and check ketones.")));
            }
        } else if (level != Consciousness.ALERT || r.hasSymptom("Convulsions")) {
            out.add(info("Blood glucose not recorded", "Check glucose in anyone with altered consciousness or convulsions."));
        }

        Double muac = v.muacCm();
        if (muac != null) {
            if (r.isUnderFive()) {
                if (muac < 11.5) {
                    out.add(crit("Severe acute malnutrition", "MUAC " + muac + " cm (< 11.5): assess for complications and "
                            + "manage as severe acute malnutrition. MUAC cut-offs apply from 6 to 59 months."));
                } else if (muac < 12.5) {
                    out.add(warn("Moderate acute malnutrition", "MUAC " + muac + " cm (11.5–12.4): enrol in supplementary "
                            + "feeding. MUAC cut-offs apply from 6 to 59 months."));
                }
            } else if (r.isObstetric() && muac < 23.0) {
                out.add(warn("Maternal undernutrition", "MUAC " + muac + " cm (< 23): refer for nutrition support."));
            }
        }
        return out;
    }

    private static String capitalise(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    private static String bp(Vitals v) {
        return "BP " + v.systolicBp() + (v.diastolicBp() != null ? "/" + v.diastolicBp() : "") + " mmHg";
    }

    private static VitalAlert crit(String title, String detail) {
        return new VitalAlert(AlertLevel.CRITICAL, title, detail);
    }

    private static VitalAlert warn(String title, String detail) {
        return new VitalAlert(AlertLevel.WARNING, title, detail);
    }

    private static VitalAlert info(String title, String detail) {
        return new VitalAlert(AlertLevel.INFO, title, detail);
    }
}
