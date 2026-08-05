import csv
import json
import random
import struct

import numpy as np
from sklearn.feature_extraction.text import TfidfVectorizer
from sklearn.linear_model import LogisticRegression
from sklearn.metrics import accuracy_score, f1_score
from sklearn.model_selection import train_test_split

from features import build_feature_matrix, compute_idf
from obfuscate import apply_random_obfuscation

random.seed(42)
np.random.seed(42)

N_BUCKETS = 2 ** 13  # 8192 buckets -> ~64KB, and empirically better-generalizing than a larger
# hashed space at this dataset scale (more buckets = more unused capacity = worse
# generalization to unseen phrasing when training data is this limited)

# Held out ENTIRELY from training (never seen in any language/instance) to test genuine
# generalization to unseen phrasing, rather than memorization of template substrings.
HELD_OUT_TEMPLATES = {"lottery_scam", "job_scam", "legit_kyc_reminder", "casual_chat"}
# Held out ENTIRELY from training (across every template) to test generalization to a
# language the model has literally never seen a single example of -- the real test of
# "any-language" support, since the mechanism relies on shared English financial loanwords
# (OTP, click, verify, link, account) carrying signal across languages via char n-grams.
HELD_OUT_LANGUAGES = {"ta", "sw"}


def load_dataset(path="raw_dataset.csv"):
    with open(path, encoding="utf-8") as f:
        return list(csv.DictReader(f))


def fit_and_eval(name, vectorize_fn, X_train_text, y_train, eval_sets):
    """vectorize_fn(list[str]) -> feature matrix. Trains a LogisticRegression and evaluates
    on each (label, texts, labels) tuple in eval_sets, both clean and obfuscated."""
    X_train = vectorize_fn(X_train_text)
    clf = LogisticRegression(max_iter=1000, class_weight="balanced")
    clf.fit(X_train, y_train)

    results = []
    for eval_name, texts, labels in eval_sets:
        clean_pred = clf.predict(vectorize_fn(texts))
        perturbed_texts = [apply_random_obfuscation(t, n_attacks=2) for t in texts]
        pert_pred = clf.predict(vectorize_fn(perturbed_texts))
        clean_f1 = f1_score(labels, clean_pred)
        pert_f1 = f1_score(labels, pert_pred)
        results.append({
            "eval": eval_name,
            "clean_acc": accuracy_score(labels, clean_pred),
            "clean_f1": clean_f1,
            "pert_acc": accuracy_score(labels, pert_pred),
            "pert_f1": pert_f1,
            "f1_drop": clean_f1 - pert_f1,
        })
    return clf, results


def main():
    rows = load_dataset()

    in_dist_rows = [r for r in rows if r["category"] not in HELD_OUT_TEMPLATES and r["language"] not in HELD_OUT_LANGUAGES]
    template_holdout_rows = [r for r in rows if r["category"] in HELD_OUT_TEMPLATES and r["language"] not in HELD_OUT_LANGUAGES]
    language_holdout_rows = [r for r in rows if r["language"] in HELD_OUT_LANGUAGES]

    texts_in = [r["text"] for r in in_dist_rows]
    labels_in = [1 if r["label"] == "scam" else 0 for r in in_dist_rows]

    X_train_text, X_test_text, y_train, y_test = train_test_split(
        texts_in, labels_in, test_size=0.25, random_state=42, stratify=labels_in
    )

    # Adversarial augmentation: obfuscated copies of the training set added to training,
    # so the model has actually seen obfuscated text (of in-distribution templates/languages
    # only -- template/language holdout sets stay completely untouched by training).
    aug_texts = [apply_random_obfuscation(t, n_attacks=2) for t in X_train_text]
    X_train_full = X_train_text + aug_texts
    y_train_full = y_train + y_train

    eval_sets = [
        ("in_distribution", X_test_text, y_test),
        ("held_out_templates", [r["text"] for r in template_holdout_rows], [1 if r["label"] == "scam" else 0 for r in template_holdout_rows]),
        ("held_out_languages", [r["text"] for r in language_holdout_rows], [1 if r["label"] == "scam" else 0 for r in language_holdout_rows]),
    ]

    print(f"Train: {len(X_train_full)} (incl. augmented) | in-dist test: {len(X_test_text)} | "
          f"template-holdout: {len(template_holdout_rows)} | language-holdout: {len(language_holdout_rows)}")

    word_vec = TfidfVectorizer(analyzer="word", ngram_range=(1, 2), min_df=1)
    word_vec.fit(X_train_full)
    _, word_results = fit_and_eval("word", lambda t: word_vec.transform(t), X_train_full, y_train_full, eval_sets)

    char_idf = compute_idf(X_train_full, N_BUCKETS)
    char_clf, char_results = fit_and_eval(
        "char", lambda t: build_feature_matrix(t, N_BUCKETS, idf=char_idf), X_train_full, y_train_full, eval_sets
    )

    # ================= Report =================
    lines = ["# Scam Detector — Robustness & Generalization Report\n"]
    lines.append(f"Dataset: {len(rows)} messages, {len(set(r['language'] for r in rows))} languages, "
                 f"{len(set(r['category'] for r in rows))} categories.\n")
    lines.append(f"Held-out templates (never trained on, any language): {sorted(HELD_OUT_TEMPLATES)}\n")
    lines.append(f"Held-out languages (never trained on, any template): {sorted(HELD_OUT_LANGUAGES)}\n")
    lines.append("| Model | Eval set | Clean F1 | Perturbed F1 | F1 Drop |")
    lines.append("|---|---|---|---|---|")
    for r in word_results:
        lines.append(f"| Word TF-IDF | {r['eval']} | {r['clean_f1']:.3f} | {r['pert_f1']:.3f} | {r['f1_drop']:.3f} |")
    for r in char_results:
        lines.append(f"| Char n-gram (hashed) | {r['eval']} | {r['clean_f1']:.3f} | {r['pert_f1']:.3f} | {r['f1_drop']:.3f} |")
    report_text = "\n".join(lines)
    print("\n" + report_text)

    with open("eval_report.md", "w", encoding="utf-8") as f:
        f.write(report_text + "\n")

    # ================= Export char n-gram model for Kotlin =================
    weights = char_clf.coef_[0].astype(np.float32)
    bias = float(char_clf.intercept_[0])
    idf_export = char_idf.astype(np.float32)

    with open("scam_model.bin", "wb") as f:
        f.write(struct.pack("<I", N_BUCKETS))
        f.write(struct.pack("<f", bias))
        f.write(weights.tobytes())
        f.write(idf_export.tobytes())

    with open("scam_model_meta.json", "w") as f:
        json.dump({
            "n_buckets": N_BUCKETS,
            "bias": bias,
            "ngram_sizes": [3, 4, 5],
            "hash": "fnv1a_32",
            "format": "binary: uint32 n_buckets, float32 bias, float32[n_buckets] weights, float32[n_buckets] idf, little-endian",
        }, f, indent=2)

    print(f"\nExported scam_model.bin ({N_BUCKETS} buckets, {(4 + 4 + N_BUCKETS*4*2)/1024:.1f} KB)")


if __name__ == "__main__":
    main()
