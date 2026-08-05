package com.budgettracker.app.capture

import com.budgettracker.app.util.MerchantCategorizer
import java.util.regex.Pattern

sealed class ParsedResult {
    data class TxnResult(
        val amount: Double,
        val type: com.budgettracker.app.data.TxnType,
        val merchant: String
    ) : ParsedResult()

    data class CashbackResult(val amount: Double) : ParsedResult()

    object NoMatch : ParsedResult()
}

/**
 * Parses raw SMS/notification text from banks and UPI apps into a structured transaction or
 * cashback event. This is pattern-matching against common Indian bank/UPI phrasing and will need
 * tuning over time as you see real messages your bank/apps send. Log unmatched messages
 * (see NoMatch) during testing to grow these patterns.
 */
object TransactionParser {

    // Matches "Rs.500", "Rs 500.00", "INR 500", "₹500.50" etc.
    private val amountPattern = Pattern.compile(
        "(?:rs\\.?|inr|₹)\\s?([0-9,]+(?:\\.[0-9]{1,2})?)",
        Pattern.CASE_INSENSITIVE
    )

    private val debitKeywords = listOf("debited", "spent", "paid", "sent", "withdrawn", "purchase of")
    private val creditKeywords = listOf("credited", "received")
    private val cashbackKeywords = listOf("cashback", "reward", "cash back")

    // Extracts merchant/payee after common connector phrases. Includes "from" specifically
    // because incoming/credit messages ("received from X") were previously never matched here
    // at all -- that's the main reason many credits fell back to the generic "Unknown" bucket.
    private val merchantPattern = Pattern.compile(
        "(?:to|at|towards|from)\\s+(?:VPA\\s+)?([A-Za-z0-9@._&\\- ]{2,40}?)(?:\\s+(?:using|via|on|ref|,|\\.|$))",
        Pattern.CASE_INSENSITIVE
    )

    // Fallback identifiers tried (in order) when the connector-phrase pattern above doesn't
    // match at all. A VPA or phone number is a real, stable, per-sender identifier -- using
    // one instead of the generic "Unknown" fallback is what lets renaming a vendor/contact
    // apply correctly to just that person, instead of every unrecognized sender colliding
    // into the same "Unknown" alias.
    private val vpaPattern = Pattern.compile("([a-zA-Z0-9.\\-_]{2,})@([a-zA-Z]{2,})")
    private val phonePattern = Pattern.compile("\\b([6-9]\\d{9})\\b") // Indian mobile numbers

    fun parse(text: String): ParsedResult {
        val lower = text.lowercase()
        val amount = extractAmount(text) ?: return ParsedResult.NoMatch

        val isCashback = cashbackKeywords.any { lower.contains(it) }
        if (isCashback) {
            return ParsedResult.CashbackResult(amount)
        }

        val isDebit = debitKeywords.any { lower.contains(it) }
        val isCredit = creditKeywords.any { lower.contains(it) }

        if (!isDebit && !isCredit) return ParsedResult.NoMatch

        val merchant = extractMerchant(text)
        val type = if (isDebit) com.budgettracker.app.data.TxnType.DEBIT else com.budgettracker.app.data.TxnType.CREDIT

        return ParsedResult.TxnResult(amount, type, merchant)
    }

    private fun extractAmount(text: String): Double? {
        val matcher = amountPattern.matcher(text)
        if (matcher.find()) {
            val raw = matcher.group(1)?.replace(",", "") ?: return null
            return raw.toDoubleOrNull()
        }
        return null
    }

    fun extractMerchant(text: String): String {
        val matcher = merchantPattern.matcher(text)
        if (matcher.find()) {
            var name = matcher.group(1)?.trim() ?: return fallbackIdentifier(text)
            // Clean up VPA-style handles like "zomato@icici" -> "zomato"
            if (name.contains("@")) {
                name = name.substringBefore("@")
            }
            name = name.replace(Regex("\\b(pvt|ltd|limited|india|vpa)\\b", RegexOption.IGNORE_CASE), "").trim()
            if (name.isNotBlank()) return name.replaceFirstChar { it.uppercase() }
        }
        return fallbackIdentifier(text)
    }

    /** Tries a VPA, then a phone number, found anywhere in the message, before giving up and
     * returning the generic "Unknown" -- a real identifier here is what makes vendor renaming
     * work correctly per-sender instead of merging every unrecognized message together. */
    private fun fallbackIdentifier(text: String): String {
        val vpaMatcher = vpaPattern.matcher(text)
        if (vpaMatcher.find()) {
            return vpaMatcher.group(1)?.trim()?.replaceFirstChar { it.uppercase() } ?: "Unknown"
        }
        val phoneMatcher = phonePattern.matcher(text)
        if (phoneMatcher.find()) {
            return phoneMatcher.group(1) ?: "Unknown"
        }
        return "Unknown"
    }

    fun categoryFor(merchant: String): String = MerchantCategorizer.categorize(merchant)
}
