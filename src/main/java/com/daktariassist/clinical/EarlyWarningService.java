package com.daktariassist.clinical;

import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Calculates NEWS2 (Royal College of Physicians, 2017), qSOFA and simple red-flag rules.
 * Everything here is deterministic, so these warnings appear even if the AI service is down.
 */
@Service
public class EarlyWarningService {

    public EarlyWarning assess(CaseRequest request) {
        Vitals v = request.vitalsOrEmpty();
        List<VitalAlert> alerts = new ArrayList<>(redFlagRules(request, v));
        alerts.sort(Comparator.comparing(VitalAlert::level));

        if (!request.isAdult()) {
            return new EarlyWarning(null, News2Risk.NOT_APPLICABLE, News2Risk.NOT_APPLICABLE.label(),
                    News2Risk.NOT_APPLICABLE.guidance(), List.of(), List.of(), null, false, alerts);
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
        Consciousness level = effectiveConsciousness(request, v);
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
            alerts.sort(Comparator.comparing(VitalAlert::level));
        }

        return new EarlyWarning(total, risk, risk.label(), risk.guidance(), components, missing,
                qsofa, qsofa >= 2, alerts);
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
        return out;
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
