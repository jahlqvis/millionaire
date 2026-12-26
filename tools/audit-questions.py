#!/usr/bin/env python3
"""Audit the bundled Swedish question packs for quality and balance.

Usage: python3 tools/audit-questions.py [--strict] [--pack ID]
Exit code 1 if structural/editorial errors are found, or (with --strict)
if balance thresholds are not met. Cross-pack duplicate checks always run.
"""
import argparse
import collections
import json
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RESOURCES = os.path.join(ROOT, "data", "data-local-content", "src", "main", "resources")
MANIFEST_PATH = os.path.join(RESOURCES, "question-packs.json")

GENERAL_TOTAL = 600
MIN_HARD_PER_CATEGORY = 10
MIN_EASY_PER_CATEGORY = 6
MAX_EASY_SHARE = 0.40
MIN_HARD_SHARE = 0.20
LETTER_SHARE_RANGE = (0.20, 0.30)
MIN_EXPLANATION_LENGTH = 20
MAX_EXPLANATION_LENGTH = 160
MAX_QUESTION_LENGTH = 150
MAX_OPTION_LENGTH = 60
BANNED_OPTION_PATTERNS = [
    "ovanstående",
    "samtliga",
    "alla ovan",
    "inget av",
    "vet ej",
    "vet inte",
]
THEME_ID_PATTERN = re.compile(r"[a-z0-9][a-z0-9_-]{0,63}")
RESOURCE_PATTERN = re.compile(r"/(questions\.json|question-packs/[a-zA-Z0-9_-]+\.json)")

PACK_RULES = {
    "general": {
        "expected_total": GENERAL_TOTAL,
        "id_prefix": "q",
        "allowed_categories": None,
        "min_per_category": None,
        "min_easy_per_category": MIN_EASY_PER_CATEGORY,
        "min_hard_per_category": MIN_HARD_PER_CATEGORY,
        "max_easy_share": MAX_EASY_SHARE,
        "min_hard_share": MIN_HARD_SHARE,
        "medium_share_range": None,
        "letter_share_range": LETTER_SHARE_RANGE,
    },
    "sverige": {
        "expected_total": 150,
        "id_prefix": "sverige-",
        "allowed_categories": [
            "Sverige",
            "Geografi",
            "Historia",
            "Kultur",
            "Litteratur",
            "Musik",
            "Mat",
            "Natur",
            "Vetenskap",
        ],
        "min_per_category": 12,
        "min_easy_per_category": 3,
        "min_hard_per_category": 3,
        "max_easy_share": MAX_EASY_SHARE,
        "min_hard_share": MIN_HARD_SHARE,
        "medium_share_range": (0.30, 0.50),
        "letter_share_range": LETTER_SHARE_RANGE,
    },
}


def normalize(text):
    return " ".join(text.strip().split()).lower()


def load_packs():
    with open(MANIFEST_PATH, encoding="utf-8") as file:
        manifest = json.load(file)
    if not isinstance(manifest, dict) or manifest.get("version") != 1:
        raise ValueError("Unsupported question pack manifest version")
    entries = manifest.get("packs")
    if not isinstance(entries, list) or not entries:
        raise ValueError("Manifest must contain at least one pack")
    packs = []
    seen_ids = set()
    seen_names = set()
    for entry in entries:
        if not isinstance(entry, dict):
            raise ValueError("Pack entry must be an object")
        pack_id = entry.get("id")
        name = entry.get("nameSv")
        resource = entry.get("resource")
        if not isinstance(pack_id, str) or not THEME_ID_PATTERN.fullmatch(pack_id):
            raise ValueError(f"Invalid question pack ID: {pack_id!r}")
        if not isinstance(name, str) or not name.strip():
            raise ValueError(f"Missing Swedish name for pack {pack_id}")
        if not isinstance(resource, str) or not RESOURCE_PATTERN.fullmatch(resource):
            raise ValueError(f"Invalid question pack resource for {pack_id}: {resource!r}")
        if pack_id in seen_ids:
            raise ValueError(f"Duplicate question pack ID: {pack_id}")
        if name.strip().lower() in seen_names:
            raise ValueError(f"Duplicate question pack name: {name}")
        seen_ids.add(pack_id)
        seen_names.add(name.strip().lower())
        path = os.path.join(RESOURCES, resource.lstrip("/"))
        if not os.path.isfile(path):
            raise ValueError(f"Question pack resource not found: {resource}")
        with open(path, encoding="utf-8") as file:
            data = json.load(file)
        if not isinstance(data, dict) or data.get("version") != 1 or not isinstance(data.get("questions"), list):
            raise ValueError(f"Invalid question pack format: {resource}")
        packs.append({
            "id": pack_id,
            "name": name.strip(),
            "resource": resource,
            "questions": data["questions"],
        })
    return packs


def audit_pack(pack):
    rules = PACK_RULES.get(pack["id"])
    if rules is None:
        return {
            "id": pack["id"],
            "name": pack["name"],
            "total": len(pack["questions"]),
            "difficulty": collections.Counter(),
            "letters": collections.Counter(),
            "categories": {},
            "explanation_count": 0,
            "errors": [f"No audit rules configured for pack '{pack['id']}'"],
            "warnings": [],
        }
    questions = pack["questions"]
    errors = []
    warnings = []
    ids = [q["id"] for q in questions]

    if len(set(ids)) != len(ids):
        errors.append("Duplicate question IDs")
    expected_ids = [f"{rules['id_prefix']}{i:03d}" for i in range(1, rules["expected_total"] + 1)]
    if ids != expected_ids:
        missing = sorted(set(expected_ids) - set(ids))
        extra = sorted(set(ids) - set(expected_ids))
        errors.append(
            f"Question IDs are not sequential {expected_ids[0]}..{expected_ids[-1]}; "
            f"missing {missing[:10]} extra {extra[:10]}"
        )

    texts = collections.Counter()
    explanations = collections.Counter()
    explanation_count = 0
    allowed_categories = rules["allowed_categories"]
    for q in questions:
        qid = q["id"]
        text = q["textSv"]
        options = q["options"]
        texts[normalize(text)] += 1

        if allowed_categories is not None and q["category"] not in allowed_categories:
            errors.append(f"{qid}: category '{q['category']}' is not allowed in this pack")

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
        if len(text) > MAX_QUESTION_LENGTH:
            errors.append(f"{qid}: question text longer than {MAX_QUESTION_LENGTH} characters")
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
        if any(len(t) > MAX_OPTION_LENGTH for t in option_texts):
            errors.append(f"{qid}: option text longer than {MAX_OPTION_LENGTH} characters")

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
    if total != rules["expected_total"]:
        errors.append(f"Expected {rules['expected_total']} questions, found {total}")

    for difficulty in ("EASY", "MEDIUM", "HARD"):
        if by_difficulty[difficulty] == 0:
            errors.append(f"No {difficulty} questions")

    if total:
        easy_share = by_difficulty["EASY"] / total
        hard_share = by_difficulty["HARD"] / total
        medium_share = by_difficulty["MEDIUM"] / total
        if easy_share > rules["max_easy_share"]:
            warnings.append(f"EASY share {easy_share:.0%} exceeds {rules['max_easy_share']:.0%}")
        if hard_share < rules["min_hard_share"]:
            warnings.append(f"HARD share {hard_share:.0%} is below {rules['min_hard_share']:.0%}")
        medium_range = rules.get("medium_share_range")
        if medium_range is not None:
            lo, hi = medium_range
            if not (lo <= medium_share <= hi):
                warnings.append(f"MEDIUM share {medium_share:.0%} outside {lo:.0%}-{hi:.0%}")
        lo, hi = rules["letter_share_range"]
        for letter in "ABCD":
            share = by_letter[letter] / total
            if not (lo <= share <= hi):
                warnings.append(f"Correct-answer letter {letter} share {share:.1%} outside {lo:.0%}-{hi:.0%}")

    if allowed_categories is not None:
        for category in allowed_categories:
            if category not in by_category:
                warnings.append(f"Missing category: {category}")
    min_per_category = rules.get("min_per_category")
    for category in sorted(by_category):
        counts = by_category[category]
        if min_per_category is not None and sum(counts.values()) < min_per_category:
            warnings.append(
                f"{category}: only {sum(counts.values())} questions (min {min_per_category})"
            )
        if counts["HARD"] < rules["min_hard_per_category"]:
            warnings.append(
                f"{category}: only {counts['HARD']} HARD questions (min {rules['min_hard_per_category']})"
            )
        if counts["EASY"] < rules["min_easy_per_category"]:
            warnings.append(
                f"{category}: only {counts['EASY']} EASY questions (min {rules['min_easy_per_category']})"
            )

    return {
        "id": pack["id"],
        "name": pack["name"],
        "total": total,
        "difficulty": by_difficulty,
        "letters": by_letter,
        "categories": by_category,
        "explanation_count": explanation_count,
        "errors": errors,
        "warnings": warnings,
    }


def audit_cross_pack(packs):
    errors = []
    question_owners = {}
    explanation_owners = {}
    for pack in packs:
        for q in pack["questions"]:
            owner = f"{pack['id']}:{q['id']}"
            qkey = normalize(q["textSv"])
            previous = question_owners.get(qkey)
            if previous is not None and previous[0] != pack["id"]:
                errors.append(f"Duplicate question text across packs: {previous[1]} and {owner}")
            elif previous is None:
                question_owners[qkey] = (pack["id"], owner)
            explanation = q.get("explanationSv")
            if isinstance(explanation, str) and explanation.strip():
                ekey = normalize(explanation)
                previous = explanation_owners.get(ekey)
                if previous is not None and previous[0] != pack["id"]:
                    errors.append(f"Duplicate explanation text across packs: {previous[1]} and {owner}")
                elif previous is None:
                    explanation_owners[ekey] = (pack["id"], owner)
    return errors


def print_report(report):
    total = report["total"]
    print(f"=== {report['name']} ({report['id']}) ===")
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
    print()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--strict", action="store_true", help="fail on balance warnings too")
    parser.add_argument("--pack", help="audit only the pack with this ID (cross-pack checks still run)")
    args = parser.parse_args()
    try:
        packs = load_packs()
    except (OSError, ValueError, json.JSONDecodeError) as error:
        print(f"Failed to load question packs: {error}", file=sys.stderr)
        sys.exit(1)
    selected = packs
    if args.pack:
        selected = [pack for pack in packs if pack["id"] == args.pack]
        if not selected:
            print(f"Unknown question pack: {args.pack}", file=sys.stderr)
            sys.exit(1)

    reports = [audit_pack(pack) for pack in selected]
    for report in reports:
        print_report(report)

    cross_errors = audit_cross_pack(packs)
    if cross_errors:
        print(f"Cross-pack errors ({len(cross_errors)}):")
        for error in cross_errors:
            print(f"  - {error}")
        print()

    has_errors = bool(cross_errors) or any(report["errors"] for report in reports)
    has_strict_warnings = args.strict and any(report["warnings"] for report in reports)
    if has_errors or has_strict_warnings:
        sys.exit(1)


if __name__ == "__main__":
    main()
