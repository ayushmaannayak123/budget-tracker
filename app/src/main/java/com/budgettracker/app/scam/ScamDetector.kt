package com.budgettracker.app.scam

import android.content.Context

enum class RiskLevel { LOW, MEDIUM, HIGH }

data class ScamAnalysis(
    val riskScore: Float,       // 0.0 - 1.0
    val riskLevel: RiskLevel,
    val matchedSignals: List<String>,
    val classifierScore: Float,
    val ruleScore: Float
)

/**
 * Combines the rule engine (catches novel wording via keyword matching, no training needed)
 * and the char n-gram classifier (catches obfuscated variations of learned patterns) into one
 * risk score. Weighted toward whichever signal is stronger rather than a plain average, so a
 * confident hit on either engine alone is enough to flag something.
 */
object ScamDetector {

    @Volatile private var classifier: ScamNgramClassifier? = null

    fun ensureLoaded(context: Context) {
        if (classifier == null) {
            synchronized(this) {
                if (classifier == null) {
                    classifier = ScamNgramClassifier.loadFromAssets(context.applicationContext)
                }
            }
        }
    }

    fun analyze(context: Context, rawText: String): ScamAnalysis {
        ensureLoaded(context)
        val normalized = TextNormalizer.normalize(rawText)

        val ruleResult = ScamRuleEngine.analyze(normalized)
        val classifierScore = classifier?.score(normalized) ?: 0f

        // Take the stronger of (max of the two, weighted average) so a single very confident
        // signal isn't diluted by the other engine being unsure.
        val blended = maxOf(ruleResult.score, classifierScore) * 0.7f + (ruleResult.score * 0.5f + classifierScore * 0.5f) * 0.3f
        val finalScore = blended.coerceIn(0f, 1f)

        val level = when {
            finalScore >= 0.75f -> RiskLevel.HIGH
            finalScore >= 0.45f -> RiskLevel.MEDIUM
            else -> RiskLevel.LOW
        }

        return ScamAnalysis(
            riskScore = finalScore,
            riskLevel = level,
            matchedSignals = ruleResult.matchedSignals,
            classifierScore = classifierScore,
            ruleScore = ruleResult.score
        )
    }
}
