package com.budgettracker.app.scam

import android.content.Context
import java.io.BufferedInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.exp
import kotlin.math.sqrt

/**
 * Pure-Kotlin inference for the char n-gram + logistic regression model trained offline
 * (see scam_detector_training/ in the project source for the training pipeline). No ML
 * runtime dependency -- this is just hashing and a dot product, matching features.py exactly:
 * word-boundary-padded char n-grams (n=3,4,5), FNV-1a 32-bit hash, IDF-weighted counts,
 * L2-normalized, linear model + sigmoid.
 */
class ScamNgramClassifier private constructor(
    private val nBuckets: Int,
    private val bias: Float,
    private val weights: FloatArray,
    private val idf: FloatArray
) {

    /** Returns a probability in [0, 1] that the (already-normalized) text is a scam. */
    fun score(normalizedText: String): Float {
        val counts = HashMap<Int, Float>()
        for (word in normalizedText.split(" ")) {
            if (word.isEmpty()) continue
            val padded = " $word "
            for (n in intArrayOf(3, 4, 5)) {
                if (padded.length < n) continue
                for (i in 0..padded.length - n) {
                    val gram = padded.substring(i, i + n)
                    val idx = (fnv1a(gram) % nBuckets + nBuckets) % nBuckets
                    counts[idx] = (counts[idx] ?: 0f) + 1f
                }
            }
        }

        if (counts.isEmpty()) return 0f

        // Apply IDF weighting, then L2-normalize, matching build_feature_matrix() in Python.
        var sumSquares = 0.0
        val weighted = HashMap<Int, Float>(counts.size)
        for ((idx, count) in counts) {
            val w = count * idf[idx]
            weighted[idx] = w
            sumSquares += (w * w).toDouble()
        }
        val norm = sqrt(sumSquares).toFloat().let { if (it == 0f) 1f else it }

        var logit = bias
        for ((idx, w) in weighted) {
            logit += (w / norm) * weights[idx]
        }

        return 1f / (1f + exp(-logit))
    }

    private fun fnv1a(s: String): Int {
        var h = -0x7ee3623b // 0x811C9DC5 as signed Int bit pattern
        for (b in s.toByteArray(Charsets.UTF_8)) {
            h = h xor (b.toInt() and 0xFF)
            h *= 0x01000193
        }
        return h
    }

    companion object {
        /** Loads scam_model.bin from assets. Format matches train.py's export exactly:
         * uint32 n_buckets, float32 bias, float32[n_buckets] weights, float32[n_buckets] idf,
         * all little-endian. */
        fun loadFromAssets(context: Context): ScamNgramClassifier {
            context.assets.open("scam_model.bin").use { input ->
                val bytes = BufferedInputStream(input).readBytes()
                val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)

                val nBuckets = buf.int
                val bias = buf.float
                val weights = FloatArray(nBuckets) { buf.float }
                val idf = FloatArray(nBuckets) { buf.float }

                return ScamNgramClassifier(nBuckets, bias, weights, idf)
            }
        }
    }
}
