package com.budgettracker.app.scam

import java.text.Normalizer

/**
 * Runs before either detection engine sees a message. This single layer defeats most of the
 * character-level obfuscation attacks (homoglyphs, digit-substitution/leetspeak, encoding
 * tricks) before any pattern matching or scoring happens.
 */
object TextNormalizer {

    // Cyrillic/Greek lookalikes and common leetspeak substitutions -> plain Latin.
    // Mirrors the perturbation set used to generate the training data, so the model has
    // actually seen text in both original and normalized form.
    private val HOMOGLYPHS: Map<Char, Char> = mapOf(
        'а' to 'a', 'ạ' to 'a', '@' to 'a',
        'е' to 'e', '3' to 'e',
        'о' to 'o', '0' to 'o',
        'і' to 'i', '1' to 'i', '!' to 'i',
        'с' to 'c',
        'р' to 'p',
        '$' to 's', '5' to 's',
        '|' to 'l',
        'υ' to 'u'
    )

    fun normalize(text: String): String {
        // NFKC folds compatibility characters (full-width, ligatures, etc.) into canonical form.
        val nfkc = Normalizer.normalize(text, Normalizer.Form.NFKC)
        val homoglyphsFolded = buildString(nfkc.length) {
            for (ch in nfkc) {
                append(HOMOGLYPHS[ch] ?: ch)
            }
        }
        // Collapse repeated/irregular whitespace so spacing tricks ("c l i c k") still leave
        // recognizable word boundaries for the n-gram model, and lowercase for matching.
        return homoglyphsFolded.lowercase().split(Regex("\\s+")).joinToString(" ").trim()
    }
}
