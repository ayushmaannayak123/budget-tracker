"""
Feature extraction for the char n-gram model. Deliberately hand-rolled (not sklearn's
HashingVectorizer) so the exact same hash function can be reimplemented in ~15 lines of
Kotlin, guaranteeing the Android app computes identical feature indices to what the
Python-trained weights expect.

Hash: FNV-1a 32-bit, a simple, well-documented, dependency-free hash -- easy to port exactly.
Features: char n-grams (n=3,4,5) over the normalized text (lowercased, whitespace-collapsed),
hashed into N buckets, raw counts, L2-normalized.
"""
import numpy as np
from scipy.sparse import csr_matrix

FNV_OFFSET = 0x811C9DC5
FNV_PRIME = 0x01000193
MASK32 = 0xFFFFFFFF


def fnv1a(s: str) -> int:
    h = FNV_OFFSET
    for b in s.encode("utf-8"):
        h ^= b
        h = (h * FNV_PRIME) & MASK32
    return h


def normalize(text: str) -> str:
    return " ".join(text.lower().split())


def char_ngrams(text: str, ns=(3, 4, 5)):
    """Word-boundary-aware n-grams (like sklearn's char_wb analyzer): each word is padded
    with a single boundary space and n-grams are extracted only within that word, never
    spanning into the next word. This avoids noisy cross-word fragments (e.g. "s Rs" from
    "...s Rs.5000...") diluting the genuinely discriminating substrings."""
    grams = []
    for word in text.split(" "):
        if not word:
            continue
        padded = f" {word} "
        for n in ns:
            if len(padded) < n:
                continue
            for i in range(len(padded) - n + 1):
                grams.append(padded[i:i + n])
    return grams


def hash_features(text: str, n_buckets: int) -> dict:
    """Returns {bucket_index: count} for the normalized text's char n-grams."""
    norm = normalize(text)
    counts = {}
    for gram in char_ngrams(norm):
        idx = fnv1a(gram) % n_buckets
        counts[idx] = counts.get(idx, 0) + 1
    return counts


def compute_idf(texts, n_buckets: int) -> np.ndarray:
    """Document frequency -> IDF per hashed bucket, computed from a training corpus only."""
    df = np.zeros(n_buckets, dtype=np.float64)
    for text in texts:
        buckets = set(hash_features(text, n_buckets).keys())
        for b in buckets:
            df[b] += 1
    n_docs = len(texts)
    return np.log((1 + n_docs) / (1 + df)) + 1.0  # smoothed idf, same formula sklearn uses


def build_feature_matrix(texts, n_buckets: int, idf: np.ndarray = None) -> csr_matrix:
    """Builds an L2-normalized sparse count matrix, one row per text. If `idf` is given,
    each bucket's count is multiplied by its idf weight before L2 normalization (hashed
    TF-IDF instead of raw hashed term frequency)."""
    rows, cols, data = [], [], []
    for row_idx, text in enumerate(texts):
        counts = hash_features(text, n_buckets)
        if idf is not None:
            counts = {idx: count * idf[idx] for idx, count in counts.items()}
        norm = np.sqrt(sum(v * v for v in counts.values())) or 1.0
        for idx, count in counts.items():
            rows.append(row_idx)
            cols.append(idx)
            data.append(count / norm)
    return csr_matrix((data, (rows, cols)), shape=(len(texts), n_buckets))
