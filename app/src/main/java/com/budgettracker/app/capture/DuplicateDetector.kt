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
    private const val MERGED_TEXT = "\n\n"

    // UPI and IMPS references are always 12 digits and match across the bank and the app. Longer
    // numbers are an app's own order id, which the bank never quotes, so they are not compared.
    private val reference = Regex(
        """\b(?:upi|ref(?:erence)?|refno|utr|rrn|txn|transaction)\b[\s:.#-]*(?:(?:ref|id|no|number)\b[\s:.#-]*)*(\d{12})(?!\d)""",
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
            hasSameText(a, b) && gap <= REPOST_WINDOW_MS
        } else {
            gap <= OTHER_CHANNEL_WINDOW_MS
        }
    }

    /** A merged row holds two messages, so look for the shorter text at the start of the longer. */
    private fun hasSameText(a: Transaction, b: Transaction): Boolean =
        a.rawText == b.rawText ||
            a.rawText.startsWith(b.rawText + MERGED_TEXT) || b.rawText.startsWith(a.rawText + MERGED_TEXT)

    /**
     * Keeps the stored row, but fills in what it lacks from [incoming]: the name, and the message
     * that holds the reference. Without the reference, the next payment of the same amount would
     * look like another copy of this one and be lost.
     */
    fun merge(stored: Transaction, incoming: Transaction): Transaction {
        val takeName = isUnknown(stored) && !isUnknown(incoming)
        val takeReference = referenceOf(stored.rawText) == null && referenceOf(incoming.rawText) != null
        return stored.copy(
            merchant = if (takeName) incoming.merchant else stored.merchant,
            category = if (takeName) incoming.category else stored.category,
            rawText = if (takeReference) stored.rawText + MERGED_TEXT + incoming.rawText else stored.rawText
        )
    }

    private fun isUnknown(txn: Transaction) = txn.merchant.equals("Unknown", ignoreCase = true)
}
