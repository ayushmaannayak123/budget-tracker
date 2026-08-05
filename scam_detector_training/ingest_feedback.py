"""
Merges real, user-labeled feedback (exported from the app via Settings -> "Export labeled
feedback for retraining") into the synthetic training set, so the model gets to learn from
actual messages you received, not just synthetic templates.

Usage:
1. In the app: Settings -> Scam detector -> "Export labeled feedback for retraining"
   (only exports messages you've reviewed and marked "confirmed scam" / "not a scam")
2. Share/save the exported CSV to this folder, e.g. as `feedback.csv`
3. Run: python3 ingest_feedback.py feedback.csv
4. Run: python3 train.py   (raw_dataset.csv now includes your real examples)

The exported CSV has columns: text,label,source,timestamp -- this script reformats those rows
into the same schema generate_data.py produces (text,label,language,category) and appends them
to raw_dataset.csv. Real examples are tagged language="real" and category="user_feedback" so
you can filter them out of the language/template holdout evaluation in train.py if needed (a
real example should never be held out just because its category label happens to collide with
a synthetic one).
"""
import csv
import sys


def ingest(feedback_path: str, dataset_path: str = "raw_dataset.csv"):
    with open(feedback_path, encoding="utf-8") as f:
        feedback_rows = list(csv.DictReader(f))

    if not feedback_rows:
        print("No rows found in feedback file -- nothing to ingest.")
        return

    new_rows = []
    for row in feedback_rows:
        new_rows.append({
            "text": row["text"],
            "label": row["label"],  # already "scam" or "legit"
            "language": "real",
            "category": "user_feedback",
        })

    with open(dataset_path, "a", newline="", encoding="utf-8") as f:
        writer = csv.DictWriter(f, fieldnames=["text", "label", "language", "category"])
        writer.writerows(new_rows)

    scam_count = sum(1 for r in new_rows if r["label"] == "scam")
    print(f"Ingested {len(new_rows)} real examples ({scam_count} scam, {len(new_rows) - scam_count} legit) "
          f"into {dataset_path}.")
    print("Note: these are tagged language='real', category='user_feedback' -- they're excluded "
          "from the held-out-language/held-out-template evaluation splits in train.py automatically, "
          "since those splits only hold out the synthetic language/category names.")
    print("Run train.py now to retrain with this data included.")


if __name__ == "__main__":
    if len(sys.argv) < 2:
        print("Usage: python3 ingest_feedback.py <feedback_export.csv> [raw_dataset.csv]")
        sys.exit(1)
    feedback_file = sys.argv[1]
    dataset_file = sys.argv[2] if len(sys.argv) > 2 else "raw_dataset.csv"
    ingest(feedback_file, dataset_file)
