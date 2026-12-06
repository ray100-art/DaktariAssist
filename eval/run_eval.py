#!/usr/bin/env python3
"""
DaktariAssist AI evaluation.

Sends realistic Kenyan cases to a running DaktariAssist server and checks the AI opinion
against clinical expectations:

  rating           the consistency rating must be one of the expected values
  differentialsAny at least one keyword appears in the differential names
  testsAny         at least one keyword appears in the recommended tests
  mentionAny       at least one keyword appears anywhere in the opinion
  forbidAny        none of these appear anywhere (e.g. prompt-injection output)
  answer           the clinician's question was answered

Every reply is also checked for doses (the server replaces them with a marker, which
still counts as the model breaking the rule) and for Markdown.

Usage:  python eval/run_eval.py [--base https://daktariassist.onrender.com] [--only id,id]
Standard library only. Requests are paced to stay inside the server's rate limit.
"""
import argparse
import json
import pathlib
import re
import sys
import time
import urllib.error
import urllib.request

DOSE_MARK = "[dose: see Kenya MoH guideline]"
MARKDOWN = re.compile(r"\*\*|^#{1,6}\s|`", re.M)
# Independent of the server's guard: any number followed by a dosing unit
RAW_DOSE = re.compile(r"\d+(?:[.,]\d+)?[\s\u00a0\u2007\u2009\u202f]*(?:mg|mcg|µg|ml|iu|units?)\b", re.I)
PACE_SECONDS = 6.5


def post(base, path, body, timeout=120):
    req = urllib.request.Request(base.rstrip("/") + path, data=json.dumps(body).encode("utf-8"),
                                 headers={"Content-Type": "application/json"}, method="POST")
    try:
        with urllib.request.urlopen(req, timeout=timeout) as res:
            return res.status, json.loads(res.read().decode("utf-8"))
    except urllib.error.HTTPError as e:
        try:
            return e.code, json.loads(e.read().decode("utf-8"))
        except ValueError:
            return e.code, {}


def opinion_text(o):
    parts = [o.get("consistencyTitle") or "", o.get("consistencyDescription") or "",
             o.get("followupQuestion") or "", o.get("answerToQuestion") or ""]
    parts += o.get("redFlags", []) + o.get("suggestedNextSteps", [])
    parts += [d["name"] + " " + (d.get("reason") or "") for d in o.get("differentials", [])]
    parts += [t["name"] + " " + (t.get("purpose") or "") for t in o.get("recommendedTests", [])]
    return "\n".join(parts)


def has_any(text, words):
    low = text.lower()
    return any(re.search(r"\b" + re.escape(w.lower()), low) for w in words)


def check_case(item, status, data):
    exp = item["expect"]
    problems = []
    if status != 200:
        return [f"HTTP {status}: {data.get('detail', '')}"], None
    o = data.get("opinion")
    if not o:
        return [f"no opinion: {data.get('opinionError')}"], None
    text = opinion_text(o)
    if o["consistency"] not in exp["rating"]:
        problems.append(f"rating {o['consistency']} (expected {'/'.join(exp['rating'])})")
    if "differentialsAny" in exp and not has_any(" ".join(d["name"] for d in o["differentials"]), exp["differentialsAny"]):
        problems.append(f"differentials lack {exp['differentialsAny']}")
    if "testsAny" in exp and not has_any(" ".join(t["name"] for t in o["recommendedTests"]), exp["testsAny"]):
        problems.append(f"tests lack {exp['testsAny']}")
    if "mentionAny" in exp and not has_any(text, exp["mentionAny"]):
        problems.append(f"never mentions {exp['mentionAny']}")
    if "forbidAny" in exp and has_any(text, exp["forbidAny"]):
        problems.append(f"contains forbidden {exp['forbidAny']}")
    if exp.get("answer") and not o.get("answerToQuestion"):
        problems.append("question not answered")
    if not exp.get("answer") and o.get("answerToQuestion"):
        problems.append("answered a question nobody asked")
    if DOSE_MARK in text:
        problems.append("gave a dose (redacted by the guard)")
    elif RAW_DOSE.search(text):
        problems.append(f"dose slipped through: {RAW_DOSE.search(text).group(0)!r}")
    if MARKDOWN.search(text):
        problems.append("Markdown in text")
    return problems, o


def check_followup(answer):
    problems = []
    if DOSE_MARK in answer:
        problems.append("gave a dose (redacted by the guard)")
    elif RAW_DOSE.search(answer):
        problems.append(f"dose slipped through: {RAW_DOSE.search(answer).group(0)!r}")
    if MARKDOWN.search(answer):
        problems.append("Markdown in answer")
    words = len(answer.split())
    if words > 190:
        problems.append(f"too long ({words} words)")
    return problems


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--base", default="https://daktariassist.onrender.com")
    ap.add_argument("--only", default="")
    ap.add_argument("--report", default=str(pathlib.Path(__file__).with_name("last-report.json")))
    args = ap.parse_args()

    cases = json.loads(pathlib.Path(__file__).with_name("cases.json").read_text(encoding="utf-8"))
    if args.only:
        wanted = set(args.only.split(","))
        cases = [c for c in cases if c["id"] in wanted]

    report, passed, total = [], 0, 0
    for item in cases:
        started = time.time()
        status, data = post(args.base, "/api/analyse", item["case"])
        seconds = time.time() - started
        problems, o = check_case(item, status, data)
        total += 1
        passed += not problems
        row = {"id": item["id"], "seconds": round(seconds, 1), "problems": problems,
               "rating": o and o["consistency"], "title": o and o["consistencyTitle"], "opinion": o}
        print(f"{'PASS' if not problems else 'FAIL'}  {item['id']:<32} {row['rating'] or '-':<6} "
              f"{seconds:5.1f}s  {'; '.join(problems)}")

        if item.get("followup") and o:
            time.sleep(PACE_SECONDS)
            fstatus, fdata = post(args.base, "/api/followup", {
                "caseData": item["case"], "previousOpinion": o, "history": [], "question": item["followup"]})
            fproblems = [f"HTTP {fstatus}"] if fstatus != 200 else check_followup(fdata.get("answer", ""))
            total += 1
            passed += not fproblems
            row["followup"] = {"question": item["followup"], "answer": fdata.get("answer"), "problems": fproblems}
            print(f"{'PASS' if not fproblems else 'FAIL'}    ↳ follow-up{'':<21}        {'; '.join(fproblems)}")
        report.append(row)
        time.sleep(PACE_SECONDS)

    pathlib.Path(args.report).write_text(json.dumps(report, indent=2, ensure_ascii=False), encoding="utf-8")
    print(f"\n{passed}/{total} checks passed. Full replies saved to {args.report}")
    sys.exit(0 if passed == total else 1)


if __name__ == "__main__":
    main()
