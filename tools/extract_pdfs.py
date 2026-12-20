#!/usr/bin/env python3
r"""Extract STCW Engine Reviewer (EC1-EC17) PDFs into per-deck JSON files and a validation report.

Usage:
  python tools/extract_pdfs.py --source "EC Reviewer" --out app/src/main/assets/decks --report tools/validation_report.md

Defaults are set for this repo layout.
"""
from __future__ import annotations

import argparse
import json
import os
import re
import sys
from dataclasses import dataclass, field
from typing import List, Dict, Optional

import pdfplumber

HEADER_RE = re.compile(r"(UNIVERSITY\s+OF\s+CEBU|ASSESSMENT\s+QUESTIONNAIRE|STO\s+COMPETENCY\s+\d+)", re.I)
PAGE_RE = re.compile(r"^Page\s+\d+\s+of\s+\d+\s*$", re.I)
Q_START_RE = re.compile(r"^(\d{1,2})(\s*)(\S.*)$")
OPTION_LINE_RE = re.compile(r"^([ABCD])\s+(.*)$")
OPTION_LABEL_ONLY_RE = re.compile(r"^([ABCD])\s*$")

EXPECTED_OPTIONS = ["A", "B", "C", "D"]
DECK_COUNT = 17
# Question count per deck in the source PDFs. EC14's PDF genuinely ends at Q48.
EXPECTED_COUNTS = {n: 48 if n == 14 else 50 for n in range(1, DECK_COUNT + 1)}
EXPECTED_TOTAL = sum(EXPECTED_COUNTS.values())


def normalize_text(s: str) -> str:
    # Remove (cid:N) artifacts and normalize whitespace. Keep wording.
    s = re.sub(r"\(cid:\d+\)", "", s)
    s = s.replace("\u00a0", " ")
    # Normalize whitespace (including newlines) to single spaces
    s = re.sub(r"\s+", " ", s).strip()
    return s


def join_wrapped(parts: List[str]) -> str:
    # Join wrapped line fragments. If previous ends with a hyphen and next starts
    # with a lowercase letter, join without space (mid-word hyphenation).
    out = ""
    for part in parts:
        part = part.strip()
        if not part:
            continue
        if not out:
            out = part
            continue
        if out.endswith("-") and part and part[0].islower():
            out = out[:-1] + part
        else:
            out = out + " " + part
    return normalize_text(out)


@dataclass
class Question:
    number: int
    question: str = ""
    options: Dict[str, str] = field(default_factory=dict)
    _q_parts: List[str] = field(default_factory=list)
    _opt_parts: Dict[str, List[str]] = field(default_factory=dict)
    _current_opt: Optional[str] = None

    def finish(self):
        self.question = join_wrapped(self._q_parts)
        for k in EXPECTED_OPTIONS:
            parts = self._opt_parts.get(k, [])
            self.options[k] = join_wrapped(parts)


def extract_lines(pdf_path: str) -> List[str]:
    lines: List[str] = []
    with pdfplumber.open(pdf_path) as pdf:
        for page in pdf.pages:
            text = page.extract_text() or ""
            for raw in text.split("\n"):
                line = raw.rstrip()
                if not line.strip():
                    continue
                # strip page footers
                if PAGE_RE.match(line.strip()):
                    continue
                # strip headers
                stripped = line.strip()
                if stripped.startswith("UNIVERSITY") or "ASSESSMENT QUESTIONNAIRE" in stripped.upper() or re.match(r"^\(cid:\d+\)*\s*STO COMPETENCY", stripped):
                    continue
                if re.search(r"STO\s+COMPETENCY\s+\d+\s+ASSESSMENT\s+QUESTIONNAIRE", line, re.I):
                    continue
                # remove inline cid artifacts
                line = re.sub(r"\(cid:\d+\)", "", line)
                if not line.strip():
                    continue
                lines.append(line)
    return lines


def parse_questions(lines: List[str], deck_id: str) -> List[Question]:
    questions: List[Question] = []
    current: Optional[Question] = None

    def start_question(num: int, rest: str):
        nonlocal current
        if current is not None:
            current.finish()
            questions.append(current)
        current = Question(number=num)
        current._q_parts = [rest.strip()]
        current._opt_parts = {k: [] for k in EXPECTED_OPTIONS}
        current._current_opt = None

    i = 0
    while i < len(lines):
        raw = lines[i]
        line = raw.strip()
        i += 1
        if not line:
            continue

        # Question start? Must be next expected number.
        m = Q_START_RE.match(line)
        if m:
            num = int(m.group(1))
            rest = m.group(3)
            expected = (current.number + 1) if current else 1
            if num == expected:
                # Only treat as a new question if the current one has all options started
                # (or there is no current). This prevents misreading continuation lines
                # that happen to start with a number.
                if current is None or _question_has_all_options_started(current):
                    start_question(num, rest)
                    continue
                # If current doesn't have all options started, fall through to continuation.

        if current is None:
            continue

        # Option label-only line?
        mlabel = OPTION_LABEL_ONLY_RE.match(line)
        if mlabel:
            opt = mlabel.group(1)
            if _can_accept_option(current, opt):
                current._current_opt = opt
                # Mark option as started even when text comes on following lines.
                current._opt_parts.setdefault(opt, [])
                if not current._opt_parts[opt]:
                    current._opt_parts[opt].append("")
                continue

        # Option line with text?
        mopt = OPTION_LINE_RE.match(line)
        if mopt:
            opt = mopt.group(1)
            opt_text = mopt.group(2)
            if _can_accept_option(current, opt):
                current._current_opt = opt
                current._opt_parts.setdefault(opt, []).append(opt_text)
                continue

        # Continuation line
        _append_continuation(current, line)

    if current is not None:
        current.finish()
        questions.append(current)
    return questions


def _question_has_all_options_started(q: Question) -> bool:
    return all(len(q._opt_parts.get(k, [])) > 0 for k in EXPECTED_OPTIONS)


def _can_accept_option(q: Question, opt: str) -> bool:
    # Accept option labels in order A->B->C->D.
    idx = EXPECTED_OPTIONS.index(opt)
    if len(q._opt_parts.get(opt, [])) > 0:
        return False
    if idx == 0:
        return len(q._q_parts) > 0 and q._current_opt is None
    prev = EXPECTED_OPTIONS[idx - 1]
    return len(q._opt_parts.get(prev, [])) > 0


def _append_continuation(q: Question, line: str):
    if q._current_opt is None:
        q._q_parts.append(line)
    else:
        q._opt_parts.setdefault(q._current_opt, []).append(line)


def build_deck(pdf_path: str, deck_num: int) -> dict:
    deck_id = f"e{deck_num}"
    lines = extract_lines(pdf_path)
    questions = parse_questions(lines, deck_id)
    q_objs = []
    for q in questions:
        qid = f"{deck_id}-q{q.number:02d}"
        q_objs.append({
            "id": qid,
            "question": q.question,
            "options": {k: q.options.get(k, "") for k in EXPECTED_OPTIONS},
            "correctOptionId": "A",
        })
    return {
        "id": deck_id,
        "title": f"STO Engine Competency {deck_num}",
        "source": "University of Cebu-METC - Engine",
        "questionCount": len(q_objs),
        "questions": q_objs,
    }


def validate_deck(deck: dict) -> List[str]:
    errors: List[str] = []
    did = deck["id"]
    qs = deck.get("questions", [])
    if deck.get("questionCount") != len(qs):
        errors.append(f"{did}: questionCount={deck.get('questionCount')} but actual={len(qs)}")
    deck_num = int(did[1:])
    expected = EXPECTED_COUNTS.get(deck_num)
    if expected is not None and len(qs) != expected:
        errors.append(f"{did}: expected {expected} questions, got {len(qs)}")
    seen_ids = set()
    for i, q in enumerate(qs, start=1):
        qid = q.get("id")
        expected_id = f"{did}-q{i:02d}"
        if qid != expected_id:
            errors.append(f"{did}: question {i} id is {qid!r}, expected {expected_id!r}")
        if qid in seen_ids:
            errors.append(f"{did}: duplicate id {qid}")
        seen_ids.add(qid)
        if not q.get("question"):
            errors.append(f"{did} {qid}: empty question text")
        opts = q.get("options", {})
        for k in EXPECTED_OPTIONS:
            if k not in opts:
                errors.append(f"{did} {qid}: missing option {k}")
            elif not str(opts[k]).strip():
                errors.append(f"{did} {qid}: empty option {k}")
        extra = set(opts.keys()) - set(EXPECTED_OPTIONS)
        if extra:
            errors.append(f"{did} {qid}: unexpected option keys {extra}")
        if q.get("correctOptionId") != "A":
            errors.append(f"{did} {qid}: correctOptionId is {q.get('correctOptionId')!r}, expected 'A'")
    return errors


def detect_suspicious(deck: dict) -> List[str]:
    warnings: List[str] = []
    did = deck["id"]
    for q in deck.get("questions", []):
        qid = q["id"]
        for k, v in q.get("options", {}).items():
            t = v.strip()
            if not t:
                warnings.append(f"{did} {qid} option {k}: EMPTY (no selectable text in source PDF; manual review required)")
                continue
            # Short legitimate answers (e.g. "Co", "R", "0°", "100 m") are common in these
            # decks, so only flag a short trailing fragment when the option is long enough.
            if len(t) > 12:
                m = re.search(r"\s([a-z]{1,2})$", t)
                if m and t[-1] not in ".?!%)\"'":
                    warnings.append(f"{did} {qid} option {k}: may be truncated (ends with {m.group(1)!r}): {t!r}")
            if re.search(r"[,;:\-]$", t) and len(t) > 30:
                warnings.append(f"{did} {qid} option {k}: may be truncated (ends with punctuation): {t!r}")
        qt = q.get("question", "").strip()
        if len(qt) > 20 and re.search(r"\s([a-z]{1,2})$", qt) and qt[-1] not in ".?!%)\"'":
            warnings.append(f"{did} {qid} question: may be truncated (ends with fragment): {qt[-80:]!r}")
    return warnings


def spot_check(deck: dict) -> List[str]:
    lines = []
    for q in deck.get("questions", [])[:5]:
        lines.append(f"- {q['id']}: Q: {q['question']}")
        lines.append(f"  - A (correct): {q['options']['A']}")
        lines.append(f"  - B: {q['options']['B']}")
        lines.append(f"  - C: {q['options']['C']}")
        lines.append(f"  - D: {q['options']['D']}")
    return lines


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--source", default=r"EC Reviewer")
    ap.add_argument("--out", default="app/src/main/assets/decks")
    ap.add_argument("--report", default="tools/validation_report.md")
    ap.add_argument("--copy-source", default="source-pdfs")
    args = ap.parse_args()

    os.makedirs(args.out, exist_ok=True)
    os.makedirs(os.path.dirname(args.report) or ".", exist_ok=True)
    if args.copy_source:
        os.makedirs(args.copy_source, exist_ok=True)

    all_errors: List[str] = []
    all_warnings: List[str] = []
    deck_summaries: List[str] = []
    spot_lines: List[str] = []
    total_questions = 0

    for n in range(1, DECK_COUNT + 1):
        pdf_name = f"EC{n}.pdf"
        pdf_path = os.path.join(args.source, pdf_name)
        if not os.path.exists(pdf_path):
            msg = f"e{n}: MISSING source PDF {pdf_path}"
            print(f"FAIL  {msg}")
            all_errors.append(msg)
            continue
        deck = build_deck(pdf_path, n)
        errors = validate_deck(deck)
        warnings = detect_suspicious(deck)
        total_questions += len(deck.get("questions", []))

        out_path = os.path.join(args.out, f"e{n}.json")
        with open(out_path, "w", encoding="utf-8") as f:
            json.dump(deck, f, ensure_ascii=False, indent=2)
            f.write("\n")

        # optional copy of source
        if args.copy_source:
            dst = os.path.join(args.copy_source, pdf_name)
            if not os.path.exists(dst):
                import shutil
                shutil.copy2(pdf_path, dst)

        status = "PASS" if not errors else "FAIL"
        print(f"{status}  e{n}: {len(deck['questions'])} questions, {len(warnings)} warnings, {len(errors)} errors")
        deck_summaries.append(f"| e{n} | {deck['title']} | {len(deck['questions'])} | {len(warnings)} | {len(errors)} | {status} |")
        if errors:
            all_errors.extend(errors)
        if warnings:
            all_warnings.extend(warnings)
        if n == 1:
            spot_lines = spot_check(deck)

    # Global gates
    gates = []
    def gate(name, ok, detail=""):
        gates.append((name, ok, detail))
        print(f"{'PASS' if ok else 'FAIL'}  GATE: {name}{(' - ' + detail) if detail else ''}")

    gate("17 deck JSON files exist", all(os.path.exists(os.path.join(args.out, f"e{n}.json")) for n in range(1, DECK_COUNT + 1)))
    gate(f"Total questions == {EXPECTED_TOTAL}", total_questions == EXPECTED_TOTAL, f"total={total_questions}")
    gate(
        "Every deck has its expected question count",
        all(
            json.load(open(os.path.join(args.out, f"e{n}.json"), encoding="utf-8"))["questionCount"] == EXPECTED_COUNTS[n]
            for n in range(1, DECK_COUNT + 1)
        ),
    )
    gate("Every question has 4 non-empty options A-D", not any("missing option" in e or "empty option" in e or "unexpected option" in e for e in all_errors))
    gate("Every correctOptionId == A", not any("correctOptionId" in e for e in all_errors))
    gate("Unique sequential IDs", not any("duplicate id" in e or "id is" in e for e in all_errors))
    gate("No empty question/option", not any("empty question" in e or "empty option" in e for e in all_errors))

    gate_failures = [g for g in gates if not g[1]]

    report_lines = []
    report_lines.append("# STCW Engine Reviewer Dataset Validation Report")
    report_lines.append("")
    report_lines.append("## Summary")
    report_lines.append("")
    report_lines.append(f"- Source: `{args.source}`")
    report_lines.append("- Decks: 17 (E1-E17)")
    report_lines.append(f"- Total questions: {total_questions}")
    report_lines.append(f"- Gate failures: {len(gate_failures)}")
    report_lines.append(f"- Validation errors: {len(all_errors)}")
    report_lines.append(f"- Suspicious/truncation warnings: {len(all_warnings)}")
    report_lines.append("")
    report_lines.append("## Gate Results")
    report_lines.append("")
    for name, ok, detail in gates:
        report_lines.append(f"- {'PASS' if ok else 'FAIL'}: {name}{(' — ' + detail) if detail else ''}")
    report_lines.append("")
    report_lines.append("## Per-Deck Results")
    report_lines.append("")
    report_lines.append("| Deck | Title | Questions | Warnings | Errors | Status |")
    report_lines.append("|---|---|---:|---:|---:|---|")
    report_lines.extend(deck_summaries)
    report_lines.append("")
    report_lines.append("## Spot Check (E1 Q1-Q5 vs PDF text)")
    report_lines.append("")
    report_lines.append("The following were extracted from E1 and should match the PDF:")
    report_lines.append("")
    report_lines.extend(spot_lines)
    report_lines.append("")
    report_lines.append("## Suspicious / Possibly Truncated Entries (manual review)")
    report_lines.append("")
    if all_warnings:
        for w in all_warnings:
            report_lines.append(f"- {w}")
    else:
        report_lines.append("- None detected.")
    report_lines.append("")
    report_lines.append("## Validation Errors")
    report_lines.append("")
    if all_errors:
        for e in all_errors:
            report_lines.append(f"- {e}")
    else:
        report_lines.append("- None.")
    report_lines.append("")
    report_lines.append("## Notes")
    report_lines.append("")
    report_lines.append("- Extraction uses `pdfplumber.extract_text()` and a state-machine parser.")
    report_lines.append("- Question/option text is whitespace-normalized but not paraphrased.")
    report_lines.append("- The correct answer for every question is option A's original text (`correctOptionId: \"A\"`).")
    report_lines.append("- Some PDF text layers contain clipped tokens; these are flagged above for human review.")

    with open(args.report, "w", encoding="utf-8") as f:
        f.write("\n".join(report_lines) + "\n")

    print(f"\nWrote report: {args.report}")
    print(f"Wrote decks to: {args.out}")

    if gate_failures or all_errors:
        print(f"\nFAILED: {len(gate_failures)} gate failures, {len(all_errors)} errors")
        sys.exit(1)
    else:
        print("\nALL GATES PASSED")
        sys.exit(0)


if __name__ == "__main__":
    main()
