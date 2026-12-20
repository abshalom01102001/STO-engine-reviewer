# STO Engine Reviewer

Android quiz/reviewer app for the STCW Engine exam, built from 17 EC (Engine Competency) PDFs.
Native Android, Kotlin + Jetpack Compose (Material 3), single activity, single Gradle module.
A small Flask activation API in `app.py` verifies one-time activation codes; the quiz content itself is fully offline.

## Features

- 17 deck categories (E1–E17), 848 questions total (EC14 has 48, every other deck has 50).
- **Answer key is always option A's original text** — the app never rewrites it.
- Options are shuffled on every quiz start/retry; the correct text moves with its stable original key `A`.
- Quiz: one question at a time, progress bar, immediate feedback, no timer, no going back.
- Results: score, percentage, correct/wrong counts, review wrong answers, retry missed, retry all.
- Persistence (DataStore Preferences): theme mode, per-deck best score, last score/date, missed question IDs, flashcard "needs review" flags.
- Flashcards: shuffled card order, tap to reveal answer, Got it / Needs review marks, optional review-only-flagged mode.
- Dark mode: System → Light → Dark toggle, persisted.
- Activation paywall: only pre-issued `XXXX-XXXX-XXXX` codes are accepted, one use per code, bound to the first device.
- Red engine-reviewer palette, rounded cards, edge-to-edge, back navigation.

## Build & run

Prerequisites:

- JDK 17 (Temurin recommended)
- Android SDK platform 35 and build-tools 34/35
- `ANDROID_HOME` or `local.properties` pointing at the SDK

```bash
# Windows
gradlew.bat assembleDebug
gradlew.bat test

# macOS/Linux
./gradlew assembleDebug
./gradlew test
```

Debug APK: `app/build/outputs/apk/debug/app-debug.apk`

Install on a connected device/emulator:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Regenerate the dataset

```bash
python -m pip install pdfplumber
python tools/extract_pdfs.py --source "EC Reviewer" --out app/src/main/assets/decks --report tools/validation_report.md --copy-source source-pdfs
```

The script writes `app/src/main/assets/decks/e1.json` … `e17.json` and `tools/validation_report.md`.
It prints PASS/FAIL for each deck and for global gates, and exits non-zero on any gate failure.
Some EC source PDFs have clipped text in their text layer; those entries are listed in the report for manual review.

Regenerate the launcher icon artwork (red brand, same design as the STO Deck Reviewer icon):

```bash
python tools/make_icons.py
```

## Activation backend

`app.py` is a Flask API with `POST /verify-code`, `POST /device-status`, and `GET /health`.

Storage is configured with one of:

- `DATABASE_URL` — Postgres connection string (Neon).
- `CODES_DB_PATH` — SQLite file path (local development/tests).

The server never creates a code during verification. A code must already exist in the
database, and it is marked used atomically the first time it is accepted.

Activation codes are bound to the first device that uses them. The Android app sends its
app-scoped `ANDROID_ID`; the server stores only a hash. The same device can reactivate
after a reinstall through `/device-status`, while another device is rejected.

### Hosting: Neon Postgres + Render (free, no card)

1. Create a free project at [neon.com](https://neon.com) and copy its **pooled** connection
   string. The Neon free plan does not expire; its compute auto-suspends when idle and
   resumes in under a second on the next query.
2. Create a free web service on [render.com](https://render.com) from this repo (the
   `render.yaml` blueprint does this), set the `DATABASE_URL` environment variable to the
   Neon connection string, and deploy. Note the deployed URL.
3. The deployed API is live at `https://sto-engine-reviewer-api.onrender.com` and
   `API_BASE_URL` in
   `app/src/main/java/com/virallab/STOEngineReviewer/ui/MainViewModel.kt` already points to it.
4. Do **not** use Render's free Postgres: it expires 30 days after creation.

Render's free web service sleeps after 15 minutes without traffic and takes ~1 minute to
wake; the app waits up to 60 seconds for activation/device-status calls and tells the user
the server may be waking up.

### Generate and seed codes

```bash
# Locally (SQLite):
$env:CODES_DB_PATH = "$env:TEMP\sto_engine_codes.db"
python tools/generate_codes.py --count 500 --seed-db

# Against Neon:
$env:DATABASE_URL = "<neon connection string>"
python tools/generate_codes.py --count 500 --seed-db
```

The plaintext codes are written to `activation_codes.local.txt`, which is gitignored. The
database stores only SHA-256 hashes, so that file is the only copy of the usable codes.
Back it up securely and never commit it.

Run the backend locally:

```bash
python -m pip install -r requirements-dev.txt
$env:CODES_DB_PATH = "$env:TEMP\sto_engine_codes.db"
python app.py
```

Run backend tests:

```bash
python -m pytest
```

## Project layout

- `app/src/main/assets/decks/` — generated deck JSON (`e1.json` … `e17.json`)
- `app/src/main/assets/payment/` — GCash QR code used by the paywall
- `tools/extract_pdfs.py` — repeatable PDF extraction/validation script
- `tools/generate_codes.py` — activation code generator/seeder
- `tools/make_icons.py` — launcher icon generator (red brand)
- `tools/validation_report.md` — extraction gates, spot checks, flagged entries
- `source-pdfs/` — copies of the 17 source PDFs (never modified)
- `app/src/main/java/com/virallab/STOEngineReviewer/data/` — models, deck loader, DataStore repository
- `app/src/main/java/com/virallab/STOEngineReviewer/domain/` — quiz engine, flashcard progression, activation code
- `app/src/main/java/com/virallab/STOEngineReviewer/ui/` — Compose theme, navigation, screens
- `app/src/test/java/com/virallab/STOEngineReviewer/` — JVM unit tests

## Known extraction caveats (for human review)

- Some EC source PDFs contain clipped option/question strings in their text layer (most notably EC4). Nothing was invented; the extractor copies what the PDF text layer provides and flags suspicious entries in `tools/validation_report.md`.
- Short legitimate answers (e.g. `Co`, `R`, `0°`, `100 m`) are not paraphrased.
