# Bundled question pack format

The app offers one selectable theme per bundled question pack. The existing **Blandat** theme reads `data/data-local-content/src/main/resources/questions.json` (`q001`–`q600`), and the **Sverige** theme reads `data/data-local-content/src/main/resources/question-packs/sverige.json` (`sverige-001`–`sverige-150`). Players choose one theme when setting up a game. Run `python3 tools/audit-questions.py --strict` to check every pack's balance and editorial rules; use `--pack sverige` to audit one pack (cross-pack duplicate checks still run).

## Add a theme

1. Create a UTF-8 JSON question pack in `data/data-local-content/src/main/resources/question-packs/`, using the format below. For example: `space.json`.
2. Add an entry to `data/data-local-content/src/main/resources/question-packs.json`:

   ```json
   { "id": "space", "nameSv": "Rymden", "resource": "/question-packs/space.json" }
   ```

   Add it to the manifest's `packs` array alongside the existing `general` entry. IDs must be unique, stable, lowercase and use only letters `a`–`z`, digits, `_` or `-`. Swedish display names must be unique. Resource filenames use letters, digits, `_` or `-` followed by `.json`.
3. Run `./gradlew :data:data-local-content:test` and rebuild the app. Adding packs on the TV without rebuilding is not supported.

Question IDs must be unique within a pack and should stay stable across releases. IDs can be reused in another pack: recent-use tracking distinguishes them by theme, but question texts and explanations must be unique across all bundled packs (duplicates are rejected at load time and by the audit). Previous use of the original pack is retained under the `general` ID; do not change that ID when updating the existing pack.

## Question pack format

Use UTF-8 JSON in this format:

```json
{
  "version": 1,
  "questions": [
    {
      "id": "example-001",
      "textSv": "Vad är huvudstaden i Sverige?",
      "category": "Geografi",
      "difficulty": "EASY",
      "options": [
        { "id": "A", "textSv": "Stockholm" },
        { "id": "B", "textSv": "Göteborg" },
        { "id": "C", "textSv": "Malmö" },
        { "id": "D", "textSv": "Uppsala" }
      ],
      "correctOptionId": "A",
      "explanationSv": "Stockholm har varit Sveriges huvudstad sedan 1634 och är landets största stad."
    }
  ]
}
```

- Keep IDs stable and unique within the pack; do not reuse an ID for a different question in the same pack.
- All text must be nonempty and Swedish. Difficulty must be `EASY`, `MEDIUM` or `HARD`.
- Each question must have exactly four distinct answers with IDs `A`, `B`, `C`, `D`, and `correctOptionId` must refer to one of them.
- Include a reviewed `explanationSv`: one or two factual Swedish sentences shown after the reveal with the prefix **“Visste du att?”**. The strict audit requires an explanation for every bundled question, 20–160 characters, single-line, ending with `.`, `!` or `?`, with no duplicate explanation text. The parser accepts packs without the field for backward compatibility, but bundled packs must satisfy the strict audit.
- Duplicate IDs are rejected within a pack, and duplicate question text and answer text are rejected case-insensitively within a pack; duplicate question text and explanation text are also rejected across packs. The validation also rejects invalid versions, missing fields and malformed choices.
- Theme packs have their own audit profile (for **Sverige**: 150 questions, IDs `sverige-001`–`sverige-150`, categories Sverige/Geografi/Historia/Kultur/Litteratur/Musik/Mat/Natur/Vetenskap, at least 12 questions per category, at least 3 EASY and 3 HARD per category, EASY ≤40 %, HARD ≥20 %, MEDIUM 30–50 %, and each correct-answer letter 20–30 %).
- Validation cannot determine factual accuracy, family suitability or copyright status: review those separately before adding content.

Run `./gradlew :data:data-local-content:test` to validate the manifest, every bundled pack and the parser. The app also validates them when it loads.
