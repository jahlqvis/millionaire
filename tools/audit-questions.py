#!/usr/bin/env python3
"""Audit the bundled Swedish question library for quality and balance.

Usage: python3 tools/audit-questions.py [--strict]
Exit code 1 if structural/editorial errors are found, or (with --strict)
if balance thresholds are not met.
"""
import argparse
import collections
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PATH = os.path.join(ROOT, "data", "data-local-content", "src", "main", "resources", "questions.json")

EXPECTED_TOTAL = 600
MIN_HARD_PER_CATEGORY = 10
MIN_EASY_PER_CATEGORY = 6
MAX_EASY_SHARE = 0.40
MIN_HARD_SHARE = 0.20
LETTER_SHARE_RANGE = (0.20, 0.30)
MIN_EXPLANATION_LENGTH = 20
MAX_EXPLANATION_LENGTH = 160
BANNED_OPTION_PATTERNS = [
    "ovanstående",
    "samtliga",
    "alla ovan",
    "inget av",
    "vet ej",
    "vet inte",
]


def normalize(text):
    return " ".join(text.strip().split()).lower()


def audit(questions):
    errors = []
    warnings = []
    ids = [q["id"] for q in questions]

    if len(set(ids)) != len(ids):
        errors.append("Duplicate question IDs")
    expected_ids = [f"q{i:03d}" for i in range(1, len(questions) + 1)]
    if ids != expected_ids:
        missing = sorted(set(expected_ids) - set(ids))
        errors.append(f"Question IDs are not sequential q001..q{len(questions):03d}; missing {missing[:10]}")

    texts = collections.Counter()
    explanations = collections.Counter()
    explanation_count = 0
    for q in questions:
        qid = q["id"]
        text = q["textSv"]
        options = q["options"]
        texts[normalize(text)] += 1

        explanation = q.get("explanationSv")
        if not isinstance(explanation, str) or not explanation.strip():
            errors.append(f"{qid}: missing explanationSv")
        else:
            explanation_count += 1
            if explanation != explanation.strip() or "  " in explanation or "\n" in explanation or "\r" in explanation:
                errors.append(f"{qid}: irregular whitespace in explanationSv")
            if len(explanation) < MIN_EXPLANATION_LENGTH:
                errors.append(
                    f"{qid}: explanation too short ({len(explanation)} chars, min {MIN_EXPLANATION_LENGTH})"
                )
            if len(explanation) > MAX_EXPLANATION_LENGTH:
                errors.append(
                    f"{qid}: explanation too long ({len(explanation)} chars, max {MAX_EXPLANATION_LENGTH})"
                )
            if not explanation.endswith((".", "!", "?")):
                errors.append(f"{qid}: explanation must end with '.', '!' or '?'")
            explanations[normalize(explanation)] += 1

        if not text.strip().endswith("?"):
            errors.append(f"{qid}: question text does not end with '?'")
        if text != text.strip() or "  " in text:
            errors.append(f"{qid}: irregular whitespace in question text")
        if len(options) != 4:
            errors.append(f"{qid}: expected 4 options")
            continue
        if [o["id"] for o in options] != ["A", "B", "C", "D"]:
            errors.append(f"{qid}: option IDs must be A, B, C and D")
        if q["correctOptionId"] not in {"A", "B", "C", "D"}:
            errors.append(f"{qid}: invalid correctOptionId")
        option_texts = [o["textSv"] for o in options]
        if len({normalize(t) for t in option_texts}) != 4:
            errors.append(f"{qid}: duplicate option text")
        if any(not t.strip() for t in option_texts):
            errors.append(f"{qid}: empty option text")
        if any(t != t.strip() or "  " in t for t in option_texts):
            errors.append(f"{qid}: irregular whitespace in option text")
        if any(len(t) > 70 for t in option_texts):
            warnings.append(f"{qid}: option text longer than 70 characters")

        correct = next((o["textSv"] for o in options if o["id"] == q["correctOptionId"]), "")
        for candidate in option_texts:
            if any(pattern in candidate.lower() for pattern in BANNED_OPTION_PATTERNS):
                errors.append(f"{qid}: filler option pattern in '{candidate}'")
        if len(correct.strip()) >= 4:
            pattern = r"(?<!\w)" + re.escape(correct.strip().lower()) + r"(?!\w)"
            if re.search(pattern, text.lower()):
                errors.append(f"{qid}: correct answer '{correct}' appears in the question text")

    for text, count in texts.items():
        if count > 1:
            errors.append(f"Duplicate question text ({count}x): {text}")
    for explanation, count in explanations.items():
        if count > 1:
            errors.append(f"Duplicate explanation text ({count}x): {explanation}")

    by_category = collections.defaultdict(collections.Counter)
    by_letter = collections.Counter()
    by_difficulty = collections.Counter()
    for q in questions:
        by_category[q["category"]][q["difficulty"]] += 1
        by_difficulty[q["difficulty"]] += 1
        by_letter[q["correctOptionId"]] += 1

    total = len(questions)
    if total != EXPECTED_TOTAL:
        errors.append(f"Expected {EXPECTED_TOTAL} questions, found {total}")

    for difficulty in ("EASY", "MEDIUM", "HARD"):
        if by_difficulty[difficulty] == 0:
            errors.append(f"No {difficulty} questions")

    if total:
        easy_share = by_difficulty["EASY"] / total
        hard_share = by_difficulty["HARD"] / total
        if easy_share > MAX_EASY_SHARE:
            warnings.append(f"EASY share {easy_share:.0%} exceeds {MAX_EASY_SHARE:.0%}")
        if hard_share < MIN_HARD_SHARE:
            warnings.append(f"HARD share {hard_share:.0%} is below {MIN_HARD_SHARE:.0%}")
        lo, hi = LETTER_SHARE_RANGE
        for letter in "ABCD":
            share = by_letter[letter] / total
            if not (lo <= share <= hi):
                warnings.append(f"Correct-answer letter {letter} share {share:.1%} outside {lo:.0%}-{hi:.0%}")
    for category in sorted(by_category):
        counts = by_category[category]
        if counts["HARD"] < MIN_HARD_PER_CATEGORY:
            warnings.append(f"{category}: only {counts['HARD']} HARD questions (min {MIN_HARD_PER_CATEGORY})")
        if counts["EASY"] < MIN_EASY_PER_CATEGORY:
            warnings.append(f"{category}: only {counts['EASY']} EASY questions (min {MIN_EASY_PER_CATEGORY})")

    return {
        "total": total,
        "difficulty": by_difficulty,
        "letters": by_letter,
        "categories": by_category,
        "explanation_count": explanation_count,
        "errors": errors,
        "warnings": warnings,
    }


def print_report(report):
    total = report["total"]
    print(f"Questions: {total}")
    print(f"Explanations: {report['explanation_count']}/{total}")
    print(
        "Difficulty: "
        + ", ".join(f"{k} {v} ({v / total:.0%})" for k, v in sorted(report["difficulty"].items()))
    )
    print("Correct letters: " + ", ".join(f"{k} {v}" for k, v in sorted(report["letters"].items())))
    print()
    print(f"{'Category':12s} {'Total':>5s} {'EASY':>5s} {'MED':>5s} {'HARD':>5s}")
    for category in sorted(report["categories"]):
        counts = report["categories"][category]
        print(
            f"{category:12s} {sum(counts.values()):5d} {counts['EASY']:5d} "
            f"{counts['MEDIUM']:5d} {counts['HARD']:5d}"
        )
    print()
    if report["warnings"]:
        print(f"Warnings ({len(report['warnings'])}):")
        for warning in report["warnings"]:
            print(f"  - {warning}")
    if report["errors"]:
        print(f"Errors ({len(report['errors'])}):")
        for error in report["errors"]:
            print(f"  - {error}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--strict", action="store_true", help="fail on balance warnings too")
    args = parser.parse_args()
    with open(PATH, encoding="utf-8") as file:
        data = json.load(file)
    report = audit(data["questions"])
    print_report(report)
    if report["errors"] or (args.strict and report["warnings"]):
        sys.exit(1)


if __name__ == "__main__":
    main()
