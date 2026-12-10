// DaktariAssist UI. Plain ES module, no dependencies.
// Every piece of server/AI text is inserted with textContent, never innerHTML.

const SYMPTOMS = [
    'Fever', 'Headache', 'Cough', 'Shortness of breath', 'Chest pain', 'Abdominal pain',
    'Vomiting', 'Diarrhoea', 'Neck stiffness', 'Confusion', 'Convulsions', 'Jaundice',
    'Night sweats', 'Weight loss', 'Rash', 'Joint pains', 'Painful urination', 'Bleeding', 'Fatigue',
];

const HISTORY = [
    'None', 'HIV+', 'Diabetes', 'Hypertension', 'Pregnancy', 'Postpartum (≤ 6 weeks)', 'Sickle cell disease',
    'Asthma / COPD', 'TB (current or past)', 'Heart disease', 'Kidney disease', 'Recent travel',
];

// WHO IMCI general danger signs and severe-pneumonia signs (shown for children under 5)
const DANGER_SIGNS = [
    'Unable to drink or breastfeed', 'Vomits everything', 'Lethargic or unconscious',
    'Chest indrawing', 'Stridor in calm child',
];

const SAMPLES = [
    {
        id: 'malaria', label: 'Fever in a young adult (malaria?)',
        data: {
            age: 26, sex: 'Male', chiefComplaint: 'High fever with chills and headache', duration: '3 days',
            symptoms: ['Fever', 'Headache', 'Joint pains', 'Vomiting'],
            vitals: { temperatureC: 38.9, systolicBp: 118, diastolicBp: 74, heartRate: 104, respiratoryRate: 20, spo2: 97, onSupplementalOxygen: false, consciousness: 'alert' },
            medicalHistory: ['Recent travel'], additionalNotes: 'Returned from Kisumu 10 days ago. No bed net.',
            proposedDiagnosis: 'Uncomplicated malaria', clinicianQuestion: 'Is outpatient treatment safe?',
        },
    },
    {
        id: 'meningitis', label: 'Fever with neck stiffness',
        data: {
            age: 19, sex: 'Female', chiefComplaint: 'Severe headache and fever', duration: '2 days',
            symptoms: ['Fever', 'Headache', 'Neck stiffness', 'Vomiting'],
            vitals: { temperatureC: 39.6, systolicBp: 98, diastolicBp: 60, heartRate: 122, respiratoryRate: 24, spo2: 96, onSupplementalOxygen: false, consciousness: 'new_confusion' },
            medicalHistory: ['None'], additionalNotes: 'Photophobia. University hostel.',
            proposedDiagnosis: 'Malaria', clinicianQuestion: '',
        },
    },
    {
        id: 'tb', label: 'Cough in a patient living with HIV',
        data: {
            age: 41, sex: 'Female', chiefComplaint: 'Cough for three weeks', duration: '3 weeks',
            symptoms: ['Cough', 'Night sweats', 'Weight loss', 'Fever'],
            vitals: { temperatureC: 37.9, systolicBp: 112, diastolicBp: 70, heartRate: 96, respiratoryRate: 22, spo2: 94, onSupplementalOxygen: false, consciousness: 'alert' },
            medicalHistory: ['HIV+'], additionalNotes: 'On ART for 4 years; missed refills recently.',
            proposedDiagnosis: 'Community-acquired pneumonia', clinicianQuestion: 'Which tests should come first?',
        },
    },
    {
        id: 'preeclampsia', label: 'Headache in pregnancy',
        data: {
            age: 24, sex: 'Female', chiefComplaint: 'Headache and blurred vision', duration: '1 day',
            symptoms: ['Headache', 'Abdominal pain'],
            vitals: { temperatureC: 36.8, systolicBp: 158, diastolicBp: 104, heartRate: 92, respiratoryRate: 18, spo2: 98, onSupplementalOxygen: false, consciousness: 'alert' },
            medicalHistory: ['Pregnancy'], additionalNotes: '34 weeks, first pregnancy. Swollen feet and face.',
            proposedDiagnosis: 'Tension headache', clinicianQuestion: '',
        },
    },
    {
        id: 'child', label: 'Child with cough and fast breathing',
        data: {
            age: 2, sex: 'Male', chiefComplaint: 'Cough and difficulty breathing', duration: '3 days',
            symptoms: ['Cough', 'Fever', 'Shortness of breath', 'Chest indrawing', 'Unable to drink or breastfeed'],
            vitals: { temperatureC: 38.4, systolicBp: null, diastolicBp: null, heartRate: 142, respiratoryRate: 48, spo2: 93, onSupplementalOxygen: false, consciousness: 'alert', bloodGlucoseMmol: 3.4, weightKg: 10.5, muacCm: 12.1 },
            medicalHistory: ['None'], additionalNotes: 'Mother reports poor feeding since yesterday.',
            proposedDiagnosis: 'Common cold', clinicianQuestion: '',
        },
    },
    {
        id: 'postpartum', label: 'Fever five days after delivery',
        data: {
            age: 23, sex: 'Female', chiefComplaint: 'Fever and lower abdominal pain', duration: '2 days',
            symptoms: ['Fever', 'Abdominal pain', 'Fatigue'],
            vitals: { temperatureC: 38.9, systolicBp: 92, diastolicBp: 58, heartRate: 124, respiratoryRate: 26, spo2: 96, onSupplementalOxygen: false, consciousness: 'alert', bloodGlucoseMmol: 6.1 },
            medicalHistory: ['Postpartum (≤ 6 weeks)'], additionalNotes: 'Home delivery 5 days ago, prolonged labour. Foul-smelling lochia.',
            proposedDiagnosis: 'Malaria', clinicianQuestion: 'What should I do before transferring her?',
        },
    },
];

const VITAL_FIELDS = ['temperatureC', 'systolicBp', 'diastolicBp', 'heartRate', 'respiratoryRate', 'spo2',
    'bloodGlucoseMmol', 'weightKg', 'muacCm'];
const OBSTETRIC = ['Pregnancy', 'Postpartum (≤ 6 weeks)'];
const RECENT_KEY = 'daktari.recent.v1';
const ACK_KEY = 'daktari.ack.v1';

const $ = (sel, root = document) => root.querySelector(sel);

/** Small element builder: el('p', {class: 'x'}, 'text', child) */
function el(tag, attrs = {}, ...children) {
    const node = document.createElement(tag);
    for (const [k, v] of Object.entries(attrs)) {
        if (v == null || v === false) continue;
        if (k === 'class') node.className = v;
        else node.setAttribute(k, v === true ? '' : v);
    }
    for (const c of children.flat()) {
        if (c == null || c === false) continue;
        node.append(c instanceof Node ? c : document.createTextNode(String(c)));
    }
    return node;
}

function icon(name, cls = 'icon') {
    const svg = document.createElementNS('http://www.w3.org/2000/svg', 'svg');
    svg.setAttribute('class', cls);
    svg.setAttribute('aria-hidden', 'true');
    const use = document.createElementNS('http://www.w3.org/2000/svg', 'use');
    use.setAttribute('href', `#i-${name}`);
    svg.append(use);
    return svg;
}

// ── State ───────────────────────────────────────────────────────────
const state = {
    lastCase: null,
    lastResult: null,
    chat: [],          // [{role, content}]
    free: [],          // chat mode turns, [{role, content}]
    busy: false,
};

// ── Chips ───────────────────────────────────────────────────────────
function chipButton(label, { removable = false } = {}) {
    const b = el('button', { type: 'button', class: 'chip', 'aria-pressed': 'false', 'data-value': label }, label);
    if (removable) b.dataset.custom = 'true';
    return b;
}

function renderChips(container, items) {
    container.replaceChildren(...items.map(i => chipButton(i)));
}

function selected(container) {
    return [...container.querySelectorAll('.chip[aria-pressed="true"]')].map(c => c.dataset.value);
}

function setSelected(container, values) {
    const wanted = new Set(values);
    for (const chip of container.querySelectorAll('.chip')) {
        if (chip.dataset.custom === 'true' && !wanted.has(chip.dataset.value)) chip.remove();
    }
    for (const v of wanted) {
        let chip = [...container.querySelectorAll('.chip')].find(c => c.dataset.value.toLowerCase() === v.toLowerCase());
        if (!chip) {
            chip = chipButton(v, { removable: true });
            container.append(chip);
        }
        chip.setAttribute('aria-pressed', 'true');
    }
    for (const chip of container.querySelectorAll('.chip')) {
        if (![...wanted].some(v => v.toLowerCase() === chip.dataset.value.toLowerCase())) {
            chip.setAttribute('aria-pressed', 'false');
        }
    }
}

function onChipClick(e) {
    const chip = e.target.closest('.chip');
    if (!chip || chip.disabled) return;
    const container = chip.parentElement;
    const on = chip.getAttribute('aria-pressed') !== 'true';
    if (!on && chip.dataset.custom === 'true') {
        chip.remove();
        return;
    }
    chip.setAttribute('aria-pressed', String(on));
    // "None" is exclusive in the history group, and so are pregnancy and postpartum
    if (container.id === 'history' && on) {
        const value = chip.dataset.value;
        const isNone = value === 'None';
        for (const other of container.querySelectorAll('.chip')) {
            if (other === chip) continue;
            const o = other.dataset.value;
            if (isNone || o === 'None' || (OBSTETRIC.includes(value) && OBSTETRIC.includes(o))) {
                other.setAttribute('aria-pressed', 'false');
            }
        }
    }
    clearFieldError(container.id === 'history' ? 'medicalHistory' : 'symptoms');
}

function addCustomSymptom() {
    const input = $('#symptom-other');
    const value = input.value.trim().replace(/\s+/g, ' ');
    if (!value) return;
    const container = $('#symptoms');
    setSelected(container, [...selected(container), value.slice(0, 80)]);
    input.value = '';
    input.focus();
}

function syncPregnancy() {
    const male = document.querySelector('input[name="sex"]:checked')?.value === 'Male';
    for (const value of OBSTETRIC) {
        const chip = $(`#history .chip[data-value="${value}"]`);
        if (!chip) continue;
        chip.disabled = male;
        if (male) chip.setAttribute('aria-pressed', 'false');
        chip.title = male ? 'Not applicable for a male patient' : '';
    }
}

function isUnderFive() {
    const raw = $('#age').value.trim();
    return raw !== '' && Number(raw) < 5;
}

/** IMCI danger signs only apply to children under five. */
function syncAge() {
    $('#danger-field').hidden = !isUnderFive();
}

// ── Form ────────────────────────────────────────────────────────────
function numberOrNull(id) {
    const raw = $(`#${id}`).value.trim();
    if (raw === '') return null;
    const n = Number(raw);
    return Number.isFinite(n) ? n : NaN;
}

function textOrNull(id) {
    const v = $(`#${id}`).value.trim();
    return v === '' ? null : v;
}

function collect() {
    const vitals = {};
    for (const f of VITAL_FIELDS) vitals[f] = numberOrNull(f);
    vitals.onSupplementalOxygen = $('#onSupplementalOxygen').checked;
    vitals.consciousness = $('#consciousness').value;
    return {
        age: numberOrNull('age'),
        sex: document.querySelector('input[name="sex"]:checked')?.value ?? null,
        chiefComplaint: textOrNull('chiefComplaint'),
        duration: textOrNull('duration'),
        symptoms: [...selected($('#symptoms')), ...(isUnderFive() ? selected($('#danger-signs')) : [])],
        vitals,
        medicalHistory: selected($('#history')),
        additionalNotes: textOrNull('additionalNotes'),
        proposedDiagnosis: textOrNull('proposedDiagnosis'),
        clinicianQuestion: textOrNull('clinicianQuestion'),
    };
}

function fill(data) {
    const form = $('#case-form');
    form.reset();
    clearErrors();
    $('#age').value = data.age ?? '';
    for (const r of form.querySelectorAll('input[name="sex"]')) r.checked = r.value === data.sex;
    for (const id of ['chiefComplaint', 'duration', 'additionalNotes', 'proposedDiagnosis', 'clinicianQuestion']) {
        $(`#${id}`).value = data[id] ?? '';
    }
    for (const f of VITAL_FIELDS) $(`#${f}`).value = data.vitals?.[f] ?? '';
    $('#onSupplementalOxygen').checked = !!data.vitals?.onSupplementalOxygen;
    $('#consciousness').value = data.vitals?.consciousness ?? 'alert';
    const symptoms = data.symptoms ?? [];
    setSelected($('#symptoms'), symptoms.filter(x => !DANGER_SIGNS.includes(x)));
    setSelected($('#danger-signs'), symptoms.filter(x => DANGER_SIGNS.includes(x)));
    setSelected($('#history'), data.medicalHistory ?? []);
    syncPregnancy();
    syncAge();
}

/** Client-side checks mirror the server's, so most mistakes are caught before a round trip. */
function validate(c) {
    const errors = {};
    const range = (key, value, min, max, label, unit = '') => {
        if (value == null) return;
        if (Number.isNaN(value) || value < min || value > max) {
            errors[key] = `${label} must be between ${min} and ${max}${unit}`;
        }
    };
    if (c.age == null) errors.age = 'Age is required';
    else range('age', c.age, 0, 120, 'Age', ' years');
    if (c.age != null && !Number.isInteger(c.age)) errors.age = 'Age must be a whole number of years';
    if (!c.sex) errors.sex = 'Sex is required';
    if (!c.chiefComplaint) errors.chiefComplaint = 'Chief complaint is required';

    const v = c.vitals;
    range('vitals.temperatureC', v.temperatureC, 25, 45, 'Temperature', ' °C');
    range('vitals.systolicBp', v.systolicBp, 40, 300, 'Systolic BP', ' mmHg');
    range('vitals.diastolicBp', v.diastolicBp, 20, 200, 'Diastolic BP', ' mmHg');
    range('vitals.heartRate', v.heartRate, 20, 250, 'Heart rate', ' bpm');
    range('vitals.respiratoryRate', v.respiratoryRate, 4, 80, 'Respiratory rate', '/min');
    range('vitals.spo2', v.spo2, 50, 100, 'SpO₂', '%');
    range('vitals.bloodGlucoseMmol', v.bloodGlucoseMmol, 0.5, 50, 'Blood glucose', ' mmol/L');
    range('vitals.weightKg', v.weightKg, 0.3, 300, 'Weight', ' kg');
    range('vitals.muacCm', v.muacCm, 5, 50, 'MUAC', ' cm');
    if ((v.systolicBp == null) !== (v.diastolicBp == null)) {
        errors['vitals.bloodPressureComplete'] = 'Enter both systolic and diastolic pressure';
    } else if (v.systolicBp != null && v.diastolicBp != null && v.diastolicBp >= v.systolicBp
        && !errors['vitals.systolicBp'] && !errors['vitals.diastolicBp']) {
        errors['vitals.bloodPressureConsistent'] = 'Systolic pressure must be higher than diastolic';
    }
    if (c.sex === 'Male' && c.medicalHistory.some(h => OBSTETRIC.includes(h))) {
        errors.pregnancyConsistent = 'Pregnancy or the postpartum period cannot be recorded for a male patient';
    }
    Object.assign(errors, identifierErrors(c));
    return errors;
}

// Patterns that look like patient identifiers. Deliberately broad: a false alarm costs a click,
// a leaked identifier cannot be taken back.
const IDENTIFIER_PATTERNS = [
    [/(?:\+?254|\b0)[\s-]?[17]\d{2}[\s-]?\d{3}[\s-]?\d{3}\b/, 'a phone number'],
    [/[\w.+-]+@[\w-]+\.[\w.]+/, 'an email address'],
    [/\b\d{7,10}\b/, 'an ID or file number'],
    [/\b(?:ip|op|mrn|nhif|sha|file|hospital|patient)\s*(?:no\.?|number|#)\s*[:#]?\s*\w*\d/i, 'a hospital or insurance number'],
    [/\b(?:name|jina)\s*[:=-]/i, 'a name'],
];

function identifierErrors(c) {
    const fields = {
        chiefComplaint: c.chiefComplaint, duration: c.duration, additionalNotes: c.additionalNotes,
        proposedDiagnosis: c.proposedDiagnosis, clinicianQuestion: c.clinicianQuestion,
        symptoms: c.symptoms.join(' · '),
    };
    const errors = {};
    for (const [key, value] of Object.entries(fields)) {
        if (!value) continue;
        const hit = IDENTIFIER_PATTERNS.find(([re]) => re.test(value));
        if (hit) errors[key] = `This looks like ${hit[1]}. Remove patient identifiers before submitting.`;
    }
    return errors;
}

const FIELD_INPUTS = {
    'vitals.bloodPressureConsistent': ['systolicBp', 'diastolicBp'],
    'vitals.bloodPressureComplete': ['systolicBp', 'diastolicBp'],
};

function clearErrors() {
    for (const p of document.querySelectorAll('.field-error')) p.textContent = '';
    for (const i of document.querySelectorAll('[aria-invalid="true"]')) i.removeAttribute('aria-invalid');
    $('.segmented').classList.remove('invalid');
    const box = $('#form-error');
    box.hidden = true;
    box.textContent = '';
}

function clearFieldError(key) {
    for (const p of document.querySelectorAll('.field-error')) {
        if (p.dataset.for.split(' ').includes(key)) p.textContent = '';
    }
}

function showErrors(errors) {
    clearErrors();
    let firstInput = null;
    for (const [key, message] of Object.entries(errors)) {
        const slot = [...document.querySelectorAll('.field-error')].find(p => p.dataset.for.split(' ').includes(key));
        if (slot && !slot.textContent) slot.textContent = message;
        const ids = FIELD_INPUTS[key] ?? [key.replace(/^vitals\./, '')];
        for (const id of ids) {
            const input = document.getElementById(id);
            if (input) {
                input.setAttribute('aria-invalid', 'true');
                firstInput ??= input;
            }
        }
        if (key === 'sex') {
            $('.segmented').classList.add('invalid');
            firstInput ??= document.querySelector('input[name="sex"]');
        }
        if (!slot) {
            const box = $('#form-error');
            box.hidden = false;
            box.textContent = message;
        }
    }
    const count = Object.keys(errors).length;
    if (count > 1 && $('#form-error').hidden) {
        const box = $('#form-error');
        box.hidden = false;
        box.textContent = `Please fix the ${count} highlighted fields.`;
    }
    firstInput?.focus();
}

// ── API ─────────────────────────────────────────────────────────────
class ApiError extends Error {
    constructor(message, status, body) {
        super(message);
        this.status = status;
        this.body = body;
    }
}

async function api(path, body) {
    let res;
    try {
        res = await fetch(path, {
            method: body === undefined ? 'GET' : 'POST',
            headers: body === undefined ? {} : { 'Content-Type': 'application/json' },
            body: body === undefined ? undefined : JSON.stringify(body),
        });
    } catch {
        throw new ApiError('Could not reach the server. Check your connection and try again.', 0);
    }
    let data = null;
    try {
        data = await res.json();
    } catch {
        // non-JSON response
    }
    if (!res.ok) {
        const starting = [502, 503, 504].includes(res.status) && !data;
        const message = data?.detail
            || (starting ? 'The server is starting up or restarting. Please try again in a minute.' : `Request failed (${res.status}).`);
        throw new ApiError(message, res.status, data);
    }
    return data;
}

function showBanner(message, kind = 'info') {
    const b = $('#banner');
    b.textContent = message;
    b.dataset.kind = kind;
    b.hidden = !message;
}

const WAKING = 'Starting the server… Free hosting sleeps when idle, so the first visit can take up to a minute.';

async function checkHealth() {
    const pill = $('#ai-status');
    const slow = setTimeout(() => showBanner(WAKING), 2500);
    try {
        const h = await api('/api/health');
        clearTimeout(slow);
        if ($('#banner').textContent === WAKING) showBanner('');
        pill.dataset.state = h.aiConfigured ? 'ok' : 'off';
        pill.textContent = h.aiConfigured ? 'AI online' : 'AI not configured';
        pill.title = h.aiConfigured ? `Model: ${h.model}` : 'Early-warning checks still work; the AI opinion is unavailable.';
    } catch {
        clearTimeout(slow);
        pill.dataset.state = 'down';
        pill.textContent = 'Server offline';
        showBanner('The server could not be reached. Check your connection; if the problem continues, try again in a minute.', 'warn');
    }
}

// ── Results ─────────────────────────────────────────────────────────
function show(which) {
    $('#state-empty').hidden = which !== 'empty';
    $('#state-loading').hidden = which !== 'loading';
    $('#state-result').hidden = which !== 'result';
    $('#results').setAttribute('aria-busy', String(which === 'loading'));
}

function sectionTitle(iconName, text, tag) {
    return el('h3', { class: 'section-title' }, icon(iconName), text,
        tag ? el('span', { class: `tag-rule${tag === 'AI' ? ' tag-ai' : ''}` }, tag === 'AI' ? 'AI-generated' : 'Rule-based') : null);
}

const FLAG_LABEL = { red: 'Red', yellow: 'Yellow', none: '—' };

function renderObstetric(ew) {
    const o = ew.obstetric;
    const card = el('section', { class: `card section meows-${o.risk}` });
    card.append(sectionTitle('heart', 'Obstetric early warning (MEOWS)', 'rules'));
    const meta = el('div', { class: 'ew-meta' });
    if (ew.qsofaScore != null) {
        meta.append(el('span', { class: `pill${ew.qsofaPositive ? ' pill-red' : ''}` }, `${ew.qsofaName} ${ew.qsofaScore}/3`));
    }
    if (o.missing.length) meta.append(el('span', { class: 'pill pill-amber' }, `Missing: ${o.missing.join(', ')}`));
    card.append(el('div', { class: 'ew' },
        el('div', { class: 'score score-meows', role: 'img', 'aria-label': `${o.redTriggers} red and ${o.yellowTriggers} yellow parameters` },
            el('div', {},
                el('div', { class: 'score-split' },
                    el('span', { class: 'n-red' }, String(o.redTriggers)), el('span', { class: 'n-sep' }, '·'),
                    el('span', { class: 'n-yellow' }, String(o.yellowTriggers))),
                el('div', { class: 'score-cap' }, 'Red · Yellow'))),
        el('div', {},
            el('p', { class: 'ew-band' }, o.label),
            el('p', { class: 'ew-guidance' }, o.guidance),
            el('p', { class: 'ew-note' }, ew.news2Guidance),
            meta.childElementCount ? meta : null)));
    const rows = o.components.map(c => el('tr', {},
        el('td', {}, c.parameter), el('td', {}, c.value),
        el('td', {}, el('span', { class: `flag flag-${c.flag}` }, FLAG_LABEL[c.flag] ?? c.flag))));
    card.append(el('details', { class: 'breakdown' },
        el('summary', {}, 'Chart breakdown'),
        el('table', { class: 'components' },
            el('thead', {}, el('tr', {}, el('th', { scope: 'col' }, 'Parameter'), el('th', { scope: 'col' }, 'Value'), el('th', { scope: 'col' }, 'Band'))),
            el('tbody', {}, rows))));
    return card;
}

function renderEarlyWarning(ew) {
    if (ew.obstetric) return renderObstetric(ew);
    const card = el('section', { class: `card section risk-${ew.news2Risk}` });
    card.append(sectionTitle('heart', 'Early warning', 'rules'));

    const scoreText = ew.news2Score == null ? '—' : String(ew.news2Score);
    const meta = el('div', { class: 'ew-meta' });
    if (ew.qsofaScore != null) {
        meta.append(el('span', { class: `pill${ew.qsofaPositive ? ' pill-red' : ''}` }, `${ew.qsofaName} ${ew.qsofaScore}/3`));
    }
    if (ew.missing?.length) {
        meta.append(el('span', { class: 'pill pill-amber' }, `Missing: ${ew.missing.join(', ')}`));
    }

    card.append(el('div', { class: 'ew' },
        el('div', { class: 'score', role: 'img', 'aria-label': `NEWS2 score ${scoreText}` },
            el('div', {}, el('div', { class: 'score-num' }, scoreText), el('div', { class: 'score-cap' }, 'NEWS2'))),
        el('div', {},
            el('p', { class: 'ew-band' }, ew.news2Risk === 'not_applicable' || ew.news2Risk === 'incomplete'
                ? ew.news2Label : `${ew.news2Label} risk`),
            el('p', { class: 'ew-guidance' }, ew.news2Guidance),
            meta.childElementCount ? meta : null)));

    if (ew.news2Components?.length) {
        const rows = ew.news2Components.map(c => el('tr', {},
            el('td', {}, c.parameter), el('td', {}, c.value),
            el('td', { class: c.points >= 3 ? 'pts-3' : c.points === 2 ? 'pts-2' : '' }, String(c.points))));
        card.append(el('details', { class: 'breakdown' },
            el('summary', {}, 'Score breakdown'),
            el('table', { class: 'components' },
                el('thead', {}, el('tr', {}, el('th', { scope: 'col' }, 'Parameter'), el('th', { scope: 'col' }, 'Value'), el('th', { scope: 'col' }, 'Points'))),
                el('tbody', {}, rows))));
    }
    return card;
}

function renderAlerts(alerts) {
    const card = el('section', { class: 'card section' });
    card.append(sectionTitle('alert', 'Safety alerts', 'rules'));
    if (!alerts.length) {
        card.append(el('p', { class: 'none-found' }, icon('check'), 'No rule-based red flags found in the data entered.'));
        return card;
    }
    const iconFor = { critical: 'alert', warning: 'alert', info: 'info' };
    card.append(el('ul', { class: 'alerts' }, alerts.map(a => el('li', { class: `alert alert-${a.level}` },
        icon(iconFor[a.level] ?? 'info'),
        el('div', {},
            el('p', { class: 'alert-title' }, el('span', { class: 'visually-hidden' }, `${a.level}: `), a.title),
            el('p', { class: 'alert-detail' }, a.detail))))));
    return card;
}

function renderOpinion(op, proposed) {
    const frag = [];
    const verdictIcon = { green: 'check', amber: 'alert', red: 'x' }[op.consistency] ?? 'info';
    frag.push(el('section', { class: `verdict verdict-${op.consistency}` },
        icon(verdictIcon),
        el('div', {},
            proposed ? el('p', { class: 'verdict-label' }, `Your diagnosis: ${proposed}`) : null,
            el('p', { class: 'verdict-title' }, op.consistencyTitle),
            op.consistencyDescription ? el('p', { class: 'verdict-desc' }, op.consistencyDescription) : null)));

    if (op.answerToQuestion) {
        frag.push(el('section', { class: 'card section' },
            sectionTitle('chat', 'Your question', 'AI'),
            el('p', { class: 'answer' }, op.answerToQuestion)));
    }

    const body = el('section', { class: 'card section' });
    body.append(sectionTitle('info', 'Second opinion', 'AI'));
    const blocks = [];
    if (op.redFlags.length) {
        blocks.push(el('div', {}, el('h4', { class: 'section-title' }, icon('alert'), 'Red flags'),
            el('ul', { class: 'list list-flags' }, op.redFlags.map(f => el('li', {}, icon('alert'), el('span', {}, f))))));
    }
    if (op.differentials.length) {
        blocks.push(el('div', {}, el('h4', { class: 'section-title' }, icon('branch'), 'Also consider'),
            el('div', { class: 'dx' }, op.differentials.map(d => el('div', { class: 'dx-item' },
                el('p', { class: 'dx-name' }, d.name), d.reason ? el('p', { class: 'dx-reason' }, d.reason) : null)))));
    }
    if (op.recommendedTests.length) {
        blocks.push(el('div', {}, el('h4', { class: 'section-title' }, icon('flask'), 'Recommended tests'),
            el('div', { class: 'tests' }, op.recommendedTests.map(t => el('div', { class: 'test' }, icon('flask'),
                el('div', {}, el('span', {}, t.name), t.purpose ? el('p', { class: 'test-purpose' }, t.purpose) : null))))));
    }
    if (op.suggestedNextSteps.length) {
        blocks.push(el('div', {}, el('h4', { class: 'section-title' }, icon('steps'), 'Suggested next steps'),
            el('ul', { class: 'list' }, op.suggestedNextSteps.map(s => el('li', {}, icon('steps'), el('span', {}, s))))));
    }
    if (op.followupQuestion) {
        blocks.push(el('div', {}, el('h4', { class: 'section-title' }, icon('question'), 'Ask the patient'),
            el('p', { class: 'ask-patient' }, icon('question'), op.followupQuestion)));
    }
    const stack = el('div', { class: 'result-stack' }, blocks);
    body.append(stack);
    if (blocks.length) frag.push(body);
    return frag;
}

function renderAiUnavailable(message) {
    const retry = el('button', { type: 'button', class: 'btn btn-ghost btn-sm', 'data-action': 'retry' }, 'Try again');
    return el('section', { class: 'notice', role: 'status' }, icon('info'),
        el('div', {},
            el('p', {}, el('strong', {}, 'AI second opinion unavailable')),
            el('p', {}, message || 'The AI service did not respond.'),
            el('p', {}, 'The rule-based checks above are still valid.'),
            retry));
}

function renderChat() {
    const card = el('section', { class: 'card section', id: 'chat-card' });
    card.append(sectionTitle('chat', 'Ask a follow-up', 'AI'));
    const log = el('div', { class: 'chat-log', id: 'chat-log', 'aria-live': 'polite' });
    card.append(log);
    const input = el('input', {
        type: 'text', id: 'chat-input', maxlength: '500', autocomplete: 'off',
        placeholder: 'e.g. What if the malaria RDT is negative?', 'aria-label': 'Follow-up question',
    });
    const send = el('button', { type: 'submit', class: 'btn btn-primary btn-sm', id: 'chat-send' }, icon('send'), 'Ask');
    const form = el('form', { class: 'chat-form', id: 'chat-form' }, input, send);
    card.append(form);
    form.addEventListener('submit', onChatSubmit);
    for (const turn of state.chat) appendTurn(log, turn.role, turn.content);
    return card;
}

function appendTurn(log, role, content, extraClass = '') {
    const node = $('#tpl-chat-turn').content.firstElementChild.cloneNode(true);
    node.classList.add(`turn-${role}`);
    if (extraClass) node.classList.add(extraClass);
    $('.turn-who', node).textContent = role === 'user' ? 'You' : extraClass ? 'Error' : 'DaktariAssist';
    $('.turn-text', node).textContent = content;
    log.append(node);
    node.scrollIntoView({ block: 'nearest', behavior: 'smooth' });
    return node;
}

function renderResult(caseData, result) {
    const root = $('#state-result');
    const stack = el('div', { class: 'result-stack' });

    stack.append(el('p', { class: 'print-only' },
        `DaktariAssist report · ${caseData.age} y ${caseData.sex} · ${caseData.chiefComplaint} · ${new Date(result.generatedAt).toLocaleString()}`));
    stack.append(renderEarlyWarning(result.earlyWarning));
    stack.append(renderAlerts(result.earlyWarning.alerts));

    if (result.opinion) {
        stack.append(...renderOpinion(result.opinion, caseData.proposedDiagnosis));
        stack.append(renderChat());
    } else {
        stack.append(renderAiUnavailable(result.opinionError));
    }

    stack.append(el('div', { class: 'result-actions' },
        el('button', { type: 'button', class: 'btn btn-ghost btn-sm', 'data-action': 'copy' }, icon('copy'), 'Copy summary'),
        el('button', { type: 'button', class: 'btn btn-ghost btn-sm', 'data-action': 'print' }, icon('print'), 'Print'),
        el('button', { type: 'button', class: 'btn btn-ghost btn-sm', 'data-action': 'new' }, icon('plus'), 'New case')));
    stack.append(el('p', { class: 'result-meta' },
        `${result.opinion ? `Model: ${result.model} · ` : ''}Generated ${new Date(result.generatedAt).toLocaleTimeString()} · ${result.disclaimer}`));

    root.replaceChildren(stack);
    show('result');
    if (window.matchMedia('(max-width: 980px)').matches) {
        root.scrollIntoView({ behavior: 'smooth', block: 'start' });
    }
}

// ── Actions ─────────────────────────────────────────────────────────
function setBusy(busy) {
    state.busy = busy;
    const btn = $('#analyse-btn');
    btn.disabled = busy;
    btn.textContent = busy ? 'Analysing…' : 'Get second opinion';
}

async function analyse(caseData) {
    if (state.busy) return;
    setBusy(true);
    show('loading');
    const note = $('#loading-note');
    note.textContent = 'This usually takes a few seconds.';
    const slow = setTimeout(() => { note.textContent = 'Still working. If the server was asleep it can take up to a minute to wake.'; }, 15000);
    try {
        const result = await api('/api/analyse', caseData);
        state.lastCase = caseData;
        state.lastResult = result;
        state.chat = [];
        renderResult(caseData, result);
        rememberCase(caseData, result);
    } catch (err) {
        if (err.status === 400 && err.body?.errors) {
            showErrors(err.body.errors);
        } else {
            const box = $('#form-error');
            box.hidden = false;
            box.textContent = err.message;
        }
        show(state.lastResult ? 'result' : 'empty');
    } finally {
        clearTimeout(slow);
        setBusy(false);
    }
}

// ── Recent cases (this browser tab only, cleared when it closes) ─────
function loadRecent() {
    try {
        return JSON.parse(sessionStorage.getItem(RECENT_KEY)) ?? [];
    } catch {
        return [];
    }
}

function rememberCase(caseData, result) {
    const recent = loadRecent().filter(r => JSON.stringify(r.caseData) !== JSON.stringify(caseData));
    recent.unshift({ id: `r${Date.now()}`, at: new Date().toISOString(), caseData, result });
    try {
        sessionStorage.setItem(RECENT_KEY, JSON.stringify(recent.slice(0, 5)));
    } catch {
        // storage full or disabled: recent cases are a convenience only
    }
    renderRecentOptions();
}

function renderRecentOptions() {
    const select = $('#sample-select');
    select.querySelector('optgroup[data-recent]')?.remove();
    const recent = loadRecent();
    if (!recent.length) return;
    const group = el('optgroup', { label: 'Recent (this tab)', 'data-recent': 'true' });
    for (const r of recent) {
        const c = r.caseData;
        const time = new Date(r.at).toLocaleTimeString([], { hour: '2-digit', minute: '2-digit' });
        group.append(el('option', { value: r.id }, `${time} · ${c.age} y ${c.sex} · ${c.proposedDiagnosis || c.chiefComplaint}`));
    }
    select.append(group);
}

async function onSubmit(e) {
    e.preventDefault();
    const c = collect();
    const errors = validate(c);
    if (Object.keys(errors).length) {
        showErrors(errors);
        return;
    }
    clearErrors();
    await analyse(c);
}

async function onChatSubmit(e) {
    e.preventDefault();
    const input = $('#chat-input');
    const send = $('#chat-send');
    const question = input.value.trim();
    if (!question || !state.lastCase) return;

    const log = $('#chat-log');
    appendTurn(log, 'user', question);
    input.value = '';
    input.disabled = true;
    send.disabled = true;
    const pending = appendTurn(log, 'assistant', 'Thinking…');
    try {
        const res = await api('/api/followup', {
            caseData: state.lastCase,
            previousOpinion: state.lastResult?.opinion ?? null,
            history: state.chat.slice(-10),
            question,
        });
        pending.remove();
        appendTurn(log, 'assistant', res.answer);
        state.chat.push({ role: 'user', content: question }, { role: 'assistant', content: res.answer.slice(0, 2000) });
    } catch (err) {
        pending.remove();
        appendTurn(log, 'assistant', err.message, 'turn-error');
        input.value = question;
    } finally {
        input.disabled = false;
        send.disabled = false;
        input.focus();
    }
}

function summaryText() {
    const c = state.lastCase;
    const r = state.lastResult;
    if (!c || !r) return '';
    const ew = r.earlyWarning;
    const v = c.vitals;
    const lines = [];
    lines.push('DaktariAssist summary');
    lines.push(`Patient: ${c.age} y, ${c.sex}. Complaint: ${c.chiefComplaint}${c.duration ? ` (${c.duration})` : ''}.`);
    const obs = [];
    if (v.temperatureC != null) obs.push(`T ${v.temperatureC} °C`);
    if (v.systolicBp != null) obs.push(`BP ${v.systolicBp}/${v.diastolicBp}`);
    if (v.heartRate != null) obs.push(`HR ${v.heartRate}`);
    if (v.respiratoryRate != null) obs.push(`RR ${v.respiratoryRate}`);
    if (v.spo2 != null) obs.push(`SpO2 ${v.spo2}%${v.onSupplementalOxygen ? ' on O2' : ''}`);
    if (obs.length) lines.push(`Obs: ${obs.join(', ')}.`);
    const measures = [];
    if (v.bloodGlucoseMmol != null) measures.push(`RBS ${v.bloodGlucoseMmol} mmol/L`);
    if (v.weightKg != null) measures.push(`Wt ${v.weightKg} kg`);
    if (v.muacCm != null) measures.push(`MUAC ${v.muacCm} cm`);
    if (measures.length) lines.push(`Measurements: ${measures.join(', ')}.`);
    if (c.proposedDiagnosis) lines.push(`Proposed diagnosis: ${c.proposedDiagnosis}.`);
    const qsofa = ew.qsofaScore != null ? ` ${ew.qsofaName} ${ew.qsofaScore}/3.` : '';
    if (ew.obstetric) {
        lines.push(`MEOWS: ${ew.obstetric.label} (${ew.obstetric.redTriggers} red, ${ew.obstetric.yellowTriggers} yellow).${qsofa}`);
    } else {
        lines.push((ew.news2Score == null ? `NEWS2: ${ew.news2Label}.` : `NEWS2: ${ew.news2Score} (${ew.news2Label}).`) + qsofa);
    }
    for (const a of ew.alerts) lines.push(`! ${a.title}: ${a.detail}`);
    const op = r.opinion;
    if (op) {
        lines.push(`Opinion (${op.consistency.toUpperCase()}): ${op.consistencyTitle}. ${op.consistencyDescription ?? ''}`.trim());
        if (op.differentials.length) lines.push(`Consider: ${op.differentials.map(d => d.name).join('; ')}.`);
        if (op.recommendedTests.length) lines.push(`Tests: ${op.recommendedTests.map(t => t.name).join('; ')}.`);
        if (op.suggestedNextSteps.length) lines.push(`Next: ${op.suggestedNextSteps.join('; ')}.`);
    }
    lines.push(r.disclaimer);
    return lines.join('\n');
}

let toastTimer;
function toast(message) {
    let t = $('.toast');
    if (!t) {
        t = el('div', { class: 'toast', role: 'status' });
        document.body.append(t);
    }
    t.textContent = message;
    t.hidden = false;
    clearTimeout(toastTimer);
    toastTimer = setTimeout(() => { t.hidden = true; }, 2200);
}

async function copySummary() {
    const text = summaryText();
    try {
        await navigator.clipboard.writeText(text);
        toast('Summary copied');
    } catch {
        // Clipboard API needs HTTPS; fall back to a hidden textarea
        const ta = el('textarea', { class: 'visually-hidden' });
        ta.value = text;
        document.body.append(ta);
        ta.select();
        const ok = document.execCommand('copy');
        ta.remove();
        toast(ok ? 'Summary copied' : 'Copy failed. Select the text manually.');
    }
}

function newCase() {
    $('#case-form').reset();
    clearErrors();
    setSelected($('#symptoms'), []);
    setSelected($('#danger-signs'), []);
    setSelected($('#history'), []);
    syncPregnancy();
    syncAge();
    state.lastCase = null;
    state.lastResult = null;
    state.chat = [];
    $('#sample-select').value = '';
    show('empty');
    $('#age').focus();
}

function onResultAction(e) {
    const btn = e.target.closest('[data-action]');
    if (!btn) return;
    switch (btn.dataset.action) {
        case 'copy': copySummary(); break;
        case 'print': window.print(); break;
        case 'new': newCase(); window.scrollTo({ top: 0, behavior: 'smooth' }); break;
        case 'retry': if (state.lastCase) analyse(state.lastCase); break;
    }
}

// ── Chat mode: free text, no case form ──────────────────────────────
// For problems that don't fit the observations (a rash, an eye, a question about referral):
// the clinician writes in their own words. Kept in this tab only (sessionStorage).
const FREE_KEY = 'daktari.chat.v1';
const MAX_FREE_TURNS = 20; // the server accepts at most 20 earlier turns
const CHAT_EXAMPLES = [
    'Adult with a painful red eye and blurred vision for two days. What should I consider?',
    '6-year-old with an itchy rash between the fingers, worse at night. Siblings are itching too.',
    'Elderly man, sudden confusion since this morning, no fever. What do I check first?',
    'When should I refer a child with suspected rheumatic heart disease?',
];

function loadFreeChat() {
    try {
        return JSON.parse(sessionStorage.getItem(FREE_KEY)) ?? [];
    } catch {
        return [];
    }
}

function saveFreeChat() {
    try {
        sessionStorage.setItem(FREE_KEY, JSON.stringify(state.free));
    } catch {
        // storage full or disabled: the chat still works for this page
    }
}

function setMode(mode, { focus = false } = {}) {
    const chat = mode === 'chat';
    for (const b of document.querySelectorAll('.mode')) b.setAttribute('aria-pressed', String(b.dataset.mode === mode));
    $('#chat-page').hidden = !chat;
    $('.layout').classList.toggle('chat-mode', chat);
    $('.skip-link').setAttribute('href', chat ? '#free-input' : '#case-form');
    $('.skip-link').textContent = chat ? 'Skip to the chat' : 'Skip to the case form';
    history.replaceState(null, '', chat ? '#chat' : location.pathname + location.search);
    if (chat) {
        renderFreeChat();
        if (focus) $('#free-input').focus();
    }
}

function renderFreeChat() {
    const log = $('#free-log');
    log.replaceChildren();
    for (const turn of state.free) appendTurn(log, turn.role, turn.content);
    $('#free-suggest').hidden = state.free.length > 0;
}

function freeError(message) {
    const input = $('#free-input');
    $('#free-error').textContent = message;
    if (message) input.setAttribute('aria-invalid', 'true');
    else input.removeAttribute('aria-invalid');
}

async function onFreeSubmit(e) {
    e.preventDefault();
    const input = $('#free-input');
    const send = $('#free-send');
    const message = input.value.trim();
    if (send.disabled) return;
    if (!message) {
        freeError('Write your question or describe the patient first.');
        input.focus();
        return;
    }
    const hit = IDENTIFIER_PATTERNS.find(([re]) => re.test(message));
    if (hit) {
        freeError(`This looks like ${hit[1]}. Remove patient identifiers before sending.`);
        input.focus();
        return;
    }
    freeError('');

    const log = $('#free-log');
    $('#free-suggest').hidden = true;
    appendTurn(log, 'user', message);
    input.value = '';
    input.disabled = true;
    send.disabled = true;
    const pending = appendTurn(log, 'assistant', 'Thinking…');
    const slow = setTimeout(() => {
        $('.turn-text', pending).textContent = 'Thinking… The server may be waking up, which can take up to a minute.';
    }, 8000);
    try {
        const res = await api('/api/chat', {
            history: state.free.slice(-MAX_FREE_TURNS).map(t => ({ role: t.role, content: t.content.slice(0, 2000) })),
            message,
        });
        pending.remove();
        appendTurn(log, 'assistant', res.answer);
        state.free.push({ role: 'user', content: message }, { role: 'assistant', content: res.answer });
        saveFreeChat();
    } catch (err) {
        pending.remove();
        appendTurn(log, 'assistant', err.message, 'turn-error');
        input.value = message;
    } finally {
        clearTimeout(slow);
        input.disabled = false;
        send.disabled = false;
        input.focus();
    }
}

function newFreeChat() {
    state.free = [];
    saveFreeChat();
    freeError('');
    $('#free-input').value = '';
    renderFreeChat();
    $('#free-input').focus();
}

function setupFreeChat() {
    state.free = loadFreeChat();
    const suggest = $('#free-suggest');
    for (const text of CHAT_EXAMPLES) {
        const b = el('button', { type: 'button' }, text);
        b.addEventListener('click', () => {
            $('#free-input').value = text;
            freeError('');
            $('#free-input').focus();
        });
        suggest.append(b);
    }
    $('#free-form').addEventListener('submit', onFreeSubmit);
    $('#free-input').addEventListener('keydown', e => {
        if (e.key === 'Enter' && !e.shiftKey && !e.isComposing) {
            e.preventDefault();
            $('#free-form').requestSubmit();
        }
    });
    $('#free-input').addEventListener('input', () => { if ($('#free-error').textContent) freeError(''); });
    $('#free-new').addEventListener('click', newFreeChat);
    for (const b of document.querySelectorAll('[data-mode]')) {
        b.addEventListener('click', () => setMode(b.dataset.mode, { focus: b.dataset.mode === 'chat' }));
    }
    if (location.hash === '#chat') setMode('chat');
}

// ── Init ────────────────────────────────────────────────────────────
function init() {
    renderChips($('#symptoms'), SYMPTOMS);
    renderChips($('#danger-signs'), DANGER_SIGNS);
    renderChips($('#history'), HISTORY);

    const select = $('#sample-select');
    const samples = el('optgroup', { label: 'Sample cases' });
    for (const s of SAMPLES) samples.append(el('option', { value: s.id }, s.label));
    select.append(samples);
    renderRecentOptions();
    select.addEventListener('change', () => {
        const sample = SAMPLES.find(s => s.id === select.value);
        if (sample) {
            fill(structuredClone(sample.data));
            return;
        }
        const recent = loadRecent().find(r => r.id === select.value);
        if (recent) {
            fill(structuredClone(recent.caseData));
            state.lastCase = recent.caseData;
            state.lastResult = recent.result;
            state.chat = [];
            renderResult(recent.caseData, recent.result);
        }
    });

    $('#age').addEventListener('input', syncAge);
    $('#danger-signs').addEventListener('click', onChipClick);
    $('#symptoms').addEventListener('click', onChipClick);
    $('#history').addEventListener('click', onChipClick);
    $('#symptom-add').addEventListener('click', addCustomSymptom);
    $('#symptom-other').addEventListener('keydown', e => {
        if (e.key === 'Enter') {
            e.preventDefault();
            addCustomSymptom();
        }
    });
    for (const r of document.querySelectorAll('input[name="sex"]')) {
        r.addEventListener('change', () => {
            syncPregnancy();
            clearFieldError('sex');
            $('.segmented').classList.remove('invalid');
        });
    }

    const form = $('#case-form');
    form.addEventListener('submit', onSubmit);
    $('#reset-btn').addEventListener('click', newCase);
    form.addEventListener('input', e => {
        const t = e.target;
        if (t.getAttribute('aria-invalid') === 'true') {
            t.removeAttribute('aria-invalid');
            clearFieldError(t.id);
            clearFieldError(`vitals.${t.id}`);
        }
    });

    $('#state-result').addEventListener('click', onResultAction);
    setupFreeChat();
    setupAcknowledgement();
    window.addEventListener('offline', () => showBanner('You are offline. The form is kept; submit again when you are back online.', 'warn'));
    window.addEventListener('online', () => { showBanner(''); checkHealth(); });
    if ('serviceWorker' in navigator) {
        navigator.serviceWorker.register('/sw.js').catch(() => { /* offline support is optional */ });
    }
    checkHealth();
}

function setupAcknowledgement() {
    const dialog = $('#ack');
    let acknowledged = false;
    try {
        acknowledged = localStorage.getItem(ACK_KEY) === 'yes';
    } catch {
        // storage disabled: ask every visit
    }
    if (acknowledged || typeof dialog.showModal !== 'function') return;
    const check = $('#ack-check');
    const ok = $('#ack-ok');
    check.addEventListener('change', () => { ok.disabled = !check.checked; });
    dialog.addEventListener('cancel', e => e.preventDefault());
    $('#ack-form').addEventListener('submit', () => {
        try {
            localStorage.setItem(ACK_KEY, 'yes');
        } catch {
            // ignore
        }
    });
    dialog.showModal();
}

init();
