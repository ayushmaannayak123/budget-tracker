# Scam Detector — Training Pipeline

This is the offline pipeline that produced `app/src/main/assets/scam_model.bin`, the char
n-gram model the Android app loads at runtime. Nothing here runs on the phone -- this is a
one-time (or occasional) training step you run on a computer, then bundle the output into the
app as an asset.

## Why this exists / what it's for

The scam detector in the app is a hybrid of two engines:
1. **Rule engine** (`app/.../scam/ScamRuleEngine.kt`) -- deterministic multilingual keyword/
   pattern matching. No training needed, lives entirely in the Kotlin source.
2. **Char n-gram classifier** (`app/.../scam/ScamNgramClassifier.kt`) -- a small trained linear
   model. This pipeline is what trains it.

## Honesty note on the training data (important)

`languages.py` contains LLM-generated transliterations for 12 languages, **not verified by
native speakers**. Quality varies -- Hindi/Spanish/Portuguese are the most reliable; Arabic
(Arabizi-style transliteration) is the least certain. This mirrors a limitation the source
research doc for this feature explicitly flagged. Before trusting this in a real deployment
for a specific language, get a native speaker to review `languages.py` and ideally add real
(anonymized) examples via `generate_data.py`.

## Files

- `languages.py` -- per-language phrase banks (greeting/urgency/warning phrases) used to build
  code-mixed message templates.
- `generate_data.py` -- scam (8 categories) and legit (6 categories, including deliberate
  "near-miss" legit messages using OTP/KYC vocabulary in benign contexts) templates, filled in
  per language. Run this first to produce `raw_dataset.csv`.
- `obfuscate.py` -- the obfuscation taxonomy (homoglyphs, keyboard typos, char insert/delete,
  word-spacing attacks, punctuation noise) used both for adversarial training augmentation and
  for the robustness evaluation.
- `features.py` -- char n-gram feature extraction using a hand-rolled FNV-1a hash (deliberately
  not sklearn's HashingVectorizer, so the exact same hash function could be reimplemented in
  Kotlin -- see `ScamNgramClassifier.kt`). Word-boundary-aware n-grams (like sklearn's
  `char_wb` analyzer), IDF-weighted, L2-normalized.
- `train.py` -- trains both a word-level TF-IDF baseline (for comparison) and the char n-gram
  model that actually gets shipped, evaluates both on three splits (in-distribution, held-out
  templates never seen in training, held-out languages never seen in training) x2 (clean and
  obfuscated), and exports `scam_model.bin` + `scam_model_meta.json`.

## Retraining / extending

```bash
pip install scikit-learn numpy scipy
python3 generate_data.py    # regenerates raw_dataset.csv
python3 train.py            # trains, evaluates, writes scam_model.bin + eval_report.md
```

Then copy `scam_model.bin` into `app/src/main/assets/`, replacing the existing one.

To add a language: add an entry to `LANGUAGES` in `languages.py` (ideally native-speaker
reviewed), then retrain. To add a scam category: add a template to `SCAM_TEMPLATES` in
`generate_data.py`. To add a rule-engine keyword (no retraining needed): edit the relevant list
in `app/.../scam/ScamRuleEngine.kt` directly.

## Feeding real feedback back into the model

In the app, every scam alert you review (marked "confirmed scam" or "not a scam" in the Scam
Alerts screen) is a real, human-labeled example — far more valuable than another synthetic
template. Settings → Scam detector → "Export labeled feedback for retraining" exports all
reviewed alerts as a CSV.

```bash
python3 ingest_feedback.py feedback.csv   # merges real examples into raw_dataset.csv
python3 train.py                          # retrains with real data included
```

Real examples are tagged `language="real", category="user_feedback"` so they're automatically
excluded from the held-out-language/held-out-template evaluation splits (which only hold out
specific *synthetic* language/category names) — they always contribute to training and to the
in-distribution eval number, which is exactly what you want for real labeled data. Do this
periodically as alerts accumulate; there's no automatic/live retraining on-device, this is a
manual "pull data, retrain, redeploy the asset" loop.

## Current results

See `eval_report.md` for the latest numbers. Headline finding: the char n-gram model is
noticeably more robust to obfuscation once trained (smaller F1 drop under adversarial
perturbation than the word-level baseline), but generalizes somewhat less well to *completely*
unseen phrasing/vocabulary than the word model does -- which is exactly why it's paired with the
rule engine rather than deployed alone. See the report for exact numbers, and treat all of them
as indicative given the training data is synthetic and template-generated, not real-world
messages.
