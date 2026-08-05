package com.budgettracker.app.scam

/**
 * Deterministic keyword/pattern matching, multilingual by construction: English financial/
 * action terms (OTP, KYC, block, refund...) stay in English even in code-mixed messages, so
 * matching them catches scams in any language immediately, with zero training data. Local-
 * language urgency/warning phrases are layered on top for extra coverage.
 *
 * This engine's job in the overall architecture is specifically to catch wording the trained
 * classifier hasn't seen enough of -- see the training report in scam_detector_training/ for
 * why that matters (the classifier alone underperforms on genuinely novel phrasing).
 */
object ScamRuleEngine {

    private val CREDENTIAL_REQUEST = listOf(
        "otp", "pin", "cvv", "password", "upi pin", "kyc", "aadhaar", "card number"
    )

    private val URGENCY = listOf(
        "urgent", "immediately", "right now", "expire", "expires", "expiring",
        // Hindi, Bengali, Tamil, Telugu, Swahili, Tagalog, Indonesian, Spanish, Portuguese,
        // Russian, Turkish, Arabic (transliterated) -- drawn from the same phrase banks used
        // to generate training data, so rule and classifier coverage stay aligned.
        "turant", "jaldi", "abhi", "joruri", "ekhoni", "udanadiyaaga", "ippozhudhu",
        "ventane", "ippude", "haraka", "sasa hivi", "agad", "ngayon din", "segera",
        "sekarang juga", "urgente", "ahora mismo", "agora mesmo", "srochno",
        "pryamo seychas", "acilen", "hemen simdi", "sor3a", "alaan"
    )

    private val THREAT = listOf(
        "block", "blocked", "suspend", "suspended", "deactivate", "frozen",
        "block ho jayega", "block hoye jabe", "block aagividum", "block avutundi",
        "itafungwa", "ma-block", "diblokir", "bloqueada", "zablokirovan",
        "bloke edilecek", "hazr al-hisab"
    )

    private val FINANCIAL_LURE = listOf(
        "refund", "prize", "lottery", "won", "congratulations", "cashback",
        "lucky draw", "earn", "registration fee", "claim your"
    )

    private val IMPERSONATION = listOf(
        "customer care", "customer support", "bank official", "calling from your bank"
    )

    private val LINK_PATTERN = Regex("""(https?://|www\.|bit\.ly|tinyurl|[a-z0-9-]+\.(xyz|top|club|info|link))""")

    data class RuleResult(val score: Float, val matchedSignals: List<String>)

    fun analyze(normalizedText: String): RuleResult {
        val signals = mutableListOf<String>()
        var score = 0f

        val hasCredentialRequest = matchAny(normalizedText, CREDENTIAL_REQUEST)
        if (hasCredentialRequest) signals.add("Requests a credential (OTP/PIN/KYC)")
        val hasUrgency = matchAny(normalizedText, URGENCY)
        if (hasUrgency) signals.add("Urgency language")
        val hasThreat = matchAny(normalizedText, THREAT)
        if (hasThreat) signals.add("Threatens account suspension")
        val hasLure = matchAny(normalizedText, FINANCIAL_LURE)
        if (hasLure) signals.add("Prize/refund/earning lure")
        val hasImpersonation = matchAny(normalizedText, IMPERSONATION)
        if (hasImpersonation) signals.add("Claims to be bank support")
        val hasLink = LINK_PATTERN.containsMatchIn(normalizedText)
        if (hasLink) signals.add("Contains a link")

        if (hasCredentialRequest) score += 0.35f
        if (hasUrgency) score += 0.15f
        if (hasThreat) score += 0.2f
        if (hasLure) score += 0.2f
        if (hasImpersonation) score += 0.15f
        if (hasLink) score += 0.1f

        // Structural bonus: the classic scam shape is (credential request OR link) combined
        // with (urgency OR threat). Either half alone is common in legitimate messages too --
        // it's the combination that's the strong signal.
        val hasActionRequest = hasCredentialRequest || hasLink
        val hasPressure = hasUrgency || hasThreat
        if (hasActionRequest && hasPressure) {
            score += 0.25f
            signals.add("Combines an action request with urgency/threat — classic scam shape")
        }

        return RuleResult(score.coerceIn(0f, 1f), signals)
    }

    private fun matchAny(text: String, keywords: List<String>): Boolean = keywords.any { text.contains(it) }
}
