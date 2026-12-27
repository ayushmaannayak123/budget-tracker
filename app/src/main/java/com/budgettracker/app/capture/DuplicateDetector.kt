package com.budgettracker.app.capture

import com.budgettracker.app.data.Transaction
import kotlin.math.abs

/**
 * One UPI payment usually arrives twice: once as a bank SMS and once as a notification from the
 * payment app. Apps also repost the same notification. Both would count the money twice.
 */
object DuplicateDetector {
    const val SAME_REFERENCE_WINDOW_MS = 24 * 60 * 60 * 1000L
    private const val OTHER_CHANNEL_WINDOW_MS = 10 * 60 * 1000L
    private const val REPOST_WINDOW_MS = 2 * 60 * 1000L

    private val reference = Regex(
        """\b(?:upi|ref(?:erence)?|refno|utr|rrn|txn|transaction)\b[\s:.#-]*(?:(?:ref|id|no|number)\b[\s:.#-]*)*(\d{9,})""",
        RegexOption.IGNORE_CASE
    )

    fun referenceOf(text: String): String? = reference.find(text)?.groupValues?.get(1)

    /** Returns the stored transaction that [incoming] repeats, or null if it is a new payment. */
    fun findDuplicate(incoming: Transaction, stored: List<Transaction>): Transaction? =
        stored.firstOrNull { isSamePayment(incoming, it) }

    private fun isSamePayment(a: Transaction, b: Transaction): Boolean {
        if (a.amount != b.amount || a.type != b.type) return false
        val gap = abs(a.timestamp - b.timestamp)
        val refA = referenceOf(a.rawText)
        val refB = referenceOf(b.rawText)
        if (refA != null && refB != null) return refA == refB && gap <= SAME_REFERENCE_WINDOW_MS

        // Two equal payments to the same shop are possible, so the same channel only counts as a
        // repeat when the text is identical and it came almost at once.
        val sameChannel = a.origin == b.origin && a.sourceApp == b.sourceApp
        return if (sameChannel) {
            a.rawText == b.rawText && gap <= REPOST_WINDOW_MS
        } else {
            gap <= OTHER_CHANNEL_WINDOW_MS
        }
    }

    /** Keeps the stored row, but takes the name from [incoming] if the stored one had none. */
    fun merge(stored: Transaction, incoming: Transaction): Transaction {
        val storedHasName = !stored.merchant.equals("Unknown", ignoreCase = true)
        val incomingHasName = !incoming.merchant.equals("Unknown", ignoreCase = true)
        if (storedHasName || !incomingHasName) return stored
        return stored.copy(merchant = incoming.merchant, category = incoming.category)
    }
}
