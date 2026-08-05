"""
Obfuscation taxonomy for adversarial augmentation and robustness testing, covering the
attack categories the source doc identified: char-level substitution/insertion/deletion,
homoglyph swaps, leetspeak, word-level spacing tricks, and combinations thereof.
"""
import random

HOMOGLYPHS = {
    "a": ["а", "ạ", "@"],   # Cyrillic a, dotted a, at-sign
    "e": ["е", "3"],         # Cyrillic e, digit 3
    "o": ["о", "0"],         # Cyrillic o, digit 0
    "i": ["і", "1", "!"],    # Cyrillic i, digit 1
    "c": ["с"],               # Cyrillic c
    "p": ["р"],               # Cyrillic p
    "s": ["$", "5"],
    "l": ["1", "|"],
    "u": ["υ"],                # Greek upsilon
}

KEYBOARD_NEIGHBORS = {
    "a": "sq", "b": "vn", "c": "xv", "d": "sf", "e": "wr", "f": "dg",
    "g": "fh", "h": "gj", "i": "uo", "j": "hk", "k": "jl", "l": "k",
    "m": "n", "n": "bm", "o": "ip", "p": "o", "q": "wa", "r": "et",
    "s": "ad", "t": "ry", "u": "yi", "v": "cb", "w": "qe", "x": "zc",
    "y": "tu", "z": "x",
}


def homoglyph_substitute(text, intensity=0.3):
    out = []
    for ch in text:
        lower = ch.lower()
        if lower in HOMOGLYPHS and random.random() < intensity:
            repl = random.choice(HOMOGLYPHS[lower])
            out.append(repl)
        else:
            out.append(ch)
    return "".join(out)


def keyboard_typo(text, intensity=0.1):
    out = list(text)
    for i, ch in enumerate(out):
        lower = ch.lower()
        if lower in KEYBOARD_NEIGHBORS and random.random() < intensity:
            out[i] = random.choice(KEYBOARD_NEIGHBORS[lower])
    return "".join(out)


def char_insert_delete(text, intensity=0.05):
    out = []
    for ch in text:
        r = random.random()
        if r < intensity / 2:
            continue  # delete
        out.append(ch)
        if r > 1 - intensity / 2:
            out.append(ch)  # duplicate/insert
    return "".join(out)


def word_spacing_attack(text, intensity=0.2):
    """Randomly removes spaces between words, or inserts spaces inside words."""
    words = text.split(" ")
    out_words = []
    i = 0
    while i < len(words):
        if random.random() < intensity and i + 1 < len(words):
            out_words.append(words[i] + words[i + 1])
            i += 2
        else:
            w = words[i]
            if len(w) > 4 and random.random() < intensity:
                pos = random.randint(1, len(w) - 1)
                w = w[:pos] + " " + w[pos:]
            out_words.append(w)
            i += 1
    return " ".join(out_words)


def punctuation_noise(text, intensity=0.15):
    noise_chars = [".", "-", "_", "*", "~"]
    out = []
    for ch in text:
        out.append(ch)
        if ch == " " and random.random() < intensity:
            out.append(random.choice(noise_chars))
    return "".join(out)


PERTURBATIONS = [homoglyph_substitute, keyboard_typo, char_insert_delete, word_spacing_attack, punctuation_noise]


def apply_random_obfuscation(text, n_attacks=2):
    """Applies a random combination of `n_attacks` perturbation functions in sequence."""
    chosen = random.sample(PERTURBATIONS, k=min(n_attacks, len(PERTURBATIONS)))
    for fn in chosen:
        text = fn(text)
    return text


def apply_all_single(text):
    """Returns a dict of {perturbation_name: perturbed_text} applying each attack alone --
    used for the per-attack-type robustness breakdown."""
    return {fn.__name__: fn(text) for fn in PERTURBATIONS}
