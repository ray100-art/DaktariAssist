# DaktariAssist — clinical second opinion

[![Build](https://github.com/ray100-art/DaktariAssist/actions/workflows/build.yml/badge.svg)](https://github.com/ray100-art/DaktariAssist/actions/workflows/build.yml) ![Java](https://img.shields.io/badge/Java-21-orange) ![Spring Boot](https://img.shields.io/badge/Spring_Boot-4.2-6DB33F) ![LLM](https://img.shields.io/badge/LLM-GPT--OSS_120B_via_Groq-555)

DaktariAssist is decision support for doctors and clinical officers in Kenya. A clinician
enters a patient's presentation, observations and proposed diagnosis. DaktariAssist answers
in two layers:

1. **Rule-based safety checks**, calculated by fixed, tested code: NEWS2 and qSOFA for adults,
   MEOWS and omqSOFA in pregnancy, WHO IMCI danger signs for children, and red-flag alerts.
   These work even when the AI is offline.
2. **An AI second opinion** that reviews the proposed diagnosis the way a supportive colleague
   would: *"the picture may also be consistent with…"*, with Kenya's disease burden in mind.

It does not replace the clinician.

**Live:** https://daktariassist.onrender.com (free hosting: the first visit after a quiet spell takes up to a minute)

| Early warning and safety alerts | AI second opinion | Pregnancy: MEOWS chart |
|---|---|---|
| ![Early warning](docs/early-warning.jpg) | ![Second opinion](docs/second-opinion.jpg) | ![MEOWS](docs/obstetric-meows.jpg) |

## Features

**Early warning (rule-based)**
- **NEWS2** (Royal College of Physicians, 2017) for adults aged 16+, with a per-parameter
  breakdown, risk band and recommended response. A partial set of observations still reports
  a band when the score is already medium or high, so a missing value never hides danger.
- **qSOFA** (Sepsis-3): RR ≥ 22, systolic BP ≤ 100, altered mentation.
- **Pregnancy and the six weeks after birth:** NEWS2 is not validated there, so the
  **MEOWS** obstetric chart is used instead (one red or two yellow parameters trigger an
  urgent review), with the obstetrically modified **omqSOFA** (RR ≥ 25, SBP ≤ 90, altered
  mentation). Pregnant teenagers get the chart too.
- **Children under five:** the WHO IMCI general danger signs (unable to drink or breastfeed,
  vomits everything, convulsions, lethargic or unconscious), chest indrawing, stridor, and
  fast breathing by age.
- **Measurements:** hypo- and hyperglycaemia from blood glucose; severe and moderate acute
  malnutrition from MUAC (6–59 months) and maternal undernutrition (MUAC < 23 cm).
- **Red-flag alerts:** hypoxaemia, shock, raised BP in pregnancy (pre-eclampsia), convulsions or
  bleeding in pregnancy, fever after childbirth, extreme temperature, heart and breathing rates,
  altered consciousness, fever with neck stiffness (meningitis), fever in sickle cell disease,
  fever with jaundice, and a positive WHO four-symptom TB screen in people living with HIV.

**AI second opinion**
- Consistency rating (green / amber / red) for the proposed diagnosis, with the reason.
- Red flags, two or three differentials with reasons, three to five tests commonly available
  in Kenya, next steps, and one question to ask the patient.
- **No doses, ever.** The prompt forbids them, and a server-side guard replaces any dose the
  model still writes with a pointer to the Kenya MoH guideline. It also strips Markdown.
- **Evaluated** against 20 realistic Kenyan cases (see [`eval/`](eval)).
- An answer to the clinician's own question, if one was asked.
- **Follow-up chat** about the same patient, with the conversation kept as context.
- **Chat mode, no form needed.** Many problems (a rash, a red eye, a referral question) don't
  need blood pressure, glucose or the other observations. The clinician describes the patient
  in their own words, or asks any clinical question, and gets likely and dangerous causes, what
  to check next, tests, initial management and when to refer. The same no-dose guard and
  identifier checks apply; early-warning scores are only calculated from the case form.

**Interface**
- Accessible form: labelled fields, keyboard-friendly symptom and history chips, inline
  validation that mirrors the server's rules, and clear error messages.
- Six sample cases (malaria, meningitis, TB/HIV, pre-eclampsia, child pneumonia, postpartum sepsis),
  and the last five cases of this browser tab.
- Copy a plain-text summary for the notes, or print a clean one-page report.
- Installable on phones and desktops as an app; the page still opens offline.
- Tells the user when the free server is waking up instead of looking stuck.
- Works on phones; no external fonts, scripts, cookies or trackers.

## Safety and security

- **No patient identifiers.** The form asks for none, blocks text that looks like a phone,
  ID, file or insurance number, email or name, and the server never stores or logs case
  content. API responses are sent with `Cache-Control: no-store`. A first-use notice and an
  [About, privacy and terms](src/main/resources/static/privacy.html) page explain where data goes
  (Kenya Data Protection Act, 2019).
- **Prompt-injection resistant.** Clinician text is wrapped in delimited `<case>` blocks that
  the model is told to treat as data, and the delimiters are stripped from user input.
- **AI output is never trusted as HTML.** The UI inserts every string with `textContent`, and
  a strict Content-Security-Policy (`script-src 'self'`, no inline scripts or styles) backs it up.
- **Validation** on every field (ranges for vitals, BP consistency, pregnancy only for female
  patients) with RFC 9457 problem responses.
- **Rate limiting** per client IP on the AI endpoints (default 10 per minute) so a public
  deployment cannot drain the API key.
- **Same-origin by default.** CORS is closed unless origins are listed explicitly.
- Security headers: CSP, `X-Frame-Options: DENY`, `nosniff`, `Referrer-Policy`, HSTS over HTTPS.

## How it works

```
Browser form
    │  POST /api/analyse
    ▼
EarlyWarningService ──▶ NEWS2, qSOFA, red-flag alerts   (rules, always returned)
    │
    ▼
PromptBuilder ──▶ Groq (GPT-OSS 120B, JSON mode) ──▶ AiResponseParser
    │                                                  (validated, size-limited)
    ▼
One response: rule-based checks + AI opinion (or opinionError if the AI is down)
```

If the AI is down or not configured, `/api/analyse` still returns `200` with the rule-based
checks and an `opinionError` message, so the clinician always gets the safety layer.

## API

| Method | Endpoint | Purpose |
|---|---|---|
| `POST` | `/api/analyse` | Early-warning checks plus the AI second opinion |
| `POST` | `/api/followup` | A follow-up question about an analysed case |
| `POST` | `/api/chat` | Free-text chat with no case form: `{"message": "…", "history": [{"role", "content"}]}` |
| `GET` | `/api/health` | Status, whether the AI key is configured, model name |
| `GET` | `/actuator/health` | Liveness/readiness for the hosting platform |

Example request:

```json
POST /api/analyse
{
  "age": 26, "sex": "Male",
  "chiefComplaint": "High fever with chills", "duration": "3 days",
  "symptoms": ["Fever", "Headache"],
  "vitals": { "temperatureC": 38.9, "systolicBp": 118, "diastolicBp": 74, "heartRate": 104,
              "respiratoryRate": 20, "spo2": 97, "onSupplementalOxygen": false,
              "consciousness": "alert" },
  "medicalHistory": ["Recent travel"],
  "proposedDiagnosis": "Uncomplicated malaria",
  "clinicianQuestion": "Is outpatient treatment safe?"
}
```

`consciousness` is one of `alert`, `new_confusion`, `voice`, `pain`, `unresponsive`.
Every observation is optional; missing ones are listed in `earlyWarning.missing`. Optional
measurements in `vitals`: `bloodGlucoseMmol`, `weightKg`, `muacCm`. Add `"Pregnancy"` or
`"Postpartum (≤ 6 weeks)"` to `medicalHistory` to get the obstetric chart in
`earlyWarning.obstetric`.

## Running locally

**Requirements:** JDK 21+, and a free API key from https://console.groq.com (optional: without
it the rule-based checks still work).

```bash
export GROQ_API_KEY=your-key        # PowerShell: $env:GROQ_API_KEY="your-key"
./mvnw spring-boot:run              # Windows: mvnw.cmd spring-boot:run
```

Open http://localhost:8080.

Run the tests (no API key needed; the AI client is mocked):

```bash
./mvnw verify
```

Evaluate the AI against the 20 clinical cases on any running server (Python 3, no packages):

```bash
python eval/run_eval.py --base http://localhost:8080
```

## Configuration

| Variable | Default | Purpose |
|---|---|---|
| `GROQ_API_KEY` | – | Groq API key. Required for the AI opinion. |
| `GROQ_MODEL` | `openai/gpt-oss-120b` | Model name |
| `AI_REASONING_EFFORT` | `low` | `low`, `medium` or `high` for reasoning models; empty to omit |
| `GROQ_API_URL` | Groq chat completions URL | Any OpenAI-compatible endpoint |
| `AI_TIMEOUT` | `45s` | Timeout for one AI call |
| `RATE_LIMIT_PER_MINUTE` | `10` | AI requests per client IP per minute |
| `DAKTARI_ALLOWED_ORIGINS` | none | Comma-separated origins allowed to call the API cross-site |
| `FORWARD_HEADERS_STRATEGY` | `none` | Set to `native` behind a proxy (Render, Nginx) |
| `CLIENT_IP_HEADER` | none | Header with the real client IP from a trusted proxy (`True-Client-IP` on Render). Leave empty when not behind one. |
| `PORT` | `8080` | HTTP port |

## Deploying

**Render (free tier):** New → Blueprint → choose this repository. `render.yaml` builds the
Dockerfile; add `GROQ_API_KEY` in the dashboard when prompted.

**Any Docker host:**

```bash
docker build -t daktariassist .
docker run -p 8080:8080 -e GROQ_API_KEY=your-key daktariassist
```

## Project structure

```
src/main/java/com/daktariassist/
├── clinical/   NEWS2, qSOFA and red-flag rules; case and vitals models
├── ai/         Groq client, prompt builder, defensive JSON parser, dose/Markdown guard
├── analysis/   Orchestration, opinion and follow-up models
├── web/        REST controller, error handling, rate limit, security headers
└── config/     Typed configuration and CORS
src/main/resources/static/   index.html, privacy.html, css/, js/, sw.js, manifest.json (no build step)
eval/                        clinical evaluation cases and runner
```

## Tech stack

| Layer | Tools |
|---|---|
| Backend | Java 21, Spring Boot 4.2 (Web MVC, Validation, Actuator), Jackson 3 |
| AI | Groq API (OpenAI-compatible), GPT-OSS 120B, JSON mode, temperature 0.2 |
| Frontend | HTML, CSS and vanilla JavaScript modules served by Spring Boot |
| Tests | JUnit 5, AssertJ, MockMvc, Mockito (150 tests), plus a live AI evaluation set |
| Delivery | GitHub Actions, Docker, Render Blueprint |

## Important

DaktariAssist is **decision support, not a medical device**, and it has not been clinically
validated. AI output can be wrong. Clinical judgement always rests with the treating clinician.

NEWS2 © Royal College of Physicians 2017. MEOWS: CEMACH 2007; Singh et al., *Anaesthesia* 2012.
qSOFA from the Third International Consensus Definitions for Sepsis (Sepsis-3); omqSOFA from
SOMANZ 2017. Danger signs and fast-breathing thresholds from the WHO IMCI chart booklet (2014).

## License

[MIT](LICENSE)
