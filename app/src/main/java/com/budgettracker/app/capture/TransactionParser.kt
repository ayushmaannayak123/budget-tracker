package com.budgettracker.app.capture

import com.budgettracker.app.data.TxnType
import com.budgettracker.app.util.MerchantCategorizer
import kotlin.math.max

sealed class ParsedResult {
    /** [cashback] is set when the same message also reports cashback earned on the payment. */
    data class TxnResult(
        val amount: Double,
        val type: TxnType,
        val merchant: String,
        val cashback: Double? = null
    ) : ParsedResult()

    data class CashbackResult(val amount: Double) : ParsedResult()

    object NoMatch : ParsedResult()
}

/**
 * Parses raw SMS/notification text from banks and UPI apps into a structured transaction or
 * cashback event. This is pattern matching against common Indian bank/UPI phrasing, so it will
 * need tuning as new wordings turn up. Add each new wording to TransactionParserTest first.
 *
 * The order of work matters:
 *  1. Throw out messages that never describe a finished payment (OTPs, failures, requests).
 *  2. Blank out verbs that did not happen ("will be debited", "if not paid", "get it credited").
 *  3. Find the first verb left. That decides debit or credit.
 *  4. Use the amount closest to that verb, ignoring balances, limits and "up to" offers.
 *  5. Throw out billers confirming a payment ("We have received your payment"). It is not income.
 */
object TransactionParser {

    /** Put between a notification's title and text, so a name at the end of the title ends there. */
    const val PART_SEPARATOR = " · "

    private const val UNKNOWN = "Unknown"
    private const val DEBIT_VERBS = "debited|deducted|spent|paid|sent|transferred|withdrawn|purchase of"
    private const val CREDIT_VERBS = "credited|received|deposited|refunded"

    // "Rs.500", "Rs 500.00", "INR 500", "₹500.50". The lookbehind stops "hours 5" reading as Rs 5.
    private val currencyAmount = Regex(
        """(?:(?<![A-Za-z0-9])(?:rs\.?|inr)|₹)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""",
        RegexOption.IGNORE_CASE
    )

    // SBI and a few others leave the currency out: "A/C X1234 debited by 250.0 on date 12Dec26".
    private val bareAmount = Regex(
        """\b(?:debited|credited)\s+(?:by|for|with)\s+([0-9][0-9,]*(?:\.[0-9]{1,2})?)\b(?!\s*%)""",
        RegexOption.IGNORE_CASE
    )

    private val verb = Regex("""\b(?:($DEBIT_VERBS)|($CREDIT_VERBS))\b""", RegexOption.IGNORE_CASE)

    // "will be debited", "to be auto-debited", "if not paid", "has not been credited"
    private val verbThatDidNotHappen = Regex(
        """\b(?:will|shall|would|can|may|could|to|must|if|once|when|until|unless|not)\s+""" +
            """(?:(?:be|been|get|not|already|you|it|is|has|have|auto|automatically)\s+)*""" +
            """(?:auto-?)?(?:$DEBIT_VERBS|$CREDIT_VERBS)\b""" +
            // Loan ads: "Get Rs 10,000 credited instantly", "You have received a loan offer"
            """|\bget\s+(?:up\s?to\s+)?(?:(?:rs\.?|inr|₹)\s*[0-9][0-9,.]*\s+)?""" +
            """(?:(?:it|the|your|money|amount|loan|cash|instantly|directly)\s+)*(?:$CREDIT_VERBS)\b""" +
            """|\breceived\s+(?:an?|your|new)\s+(?:[\w-]+\s+){0,3}offer\b""",
        RegexOption.IGNORE_CASE
    )

    private val notAFinishedPayment = Regex(
        listOf(
            """\b\d{4,8}\s+is\s+(?:your\s+|the\s+)?(?:otp|one[- ]time password|verification code)\b""",
            """\b(?:otp|one[- ]time password)\s*(?:is|for|:)""",
            // "credited for failed UPI txn" is money really coming back, so it is not a failure
            """(?<!\bfor )(?<!\bfor a )(?<!\bfor the )(?<!\bfor your )\b(?:failed|declined|unsuccessful)\b""",
            """\bcould not be (?:processed|completed)\b""",
            """\b(?:has requested|is requesting|collect request|payment request|money request)\b"""
        ).joinToString("|"),
        RegexOption.IGNORE_CASE
    )

    // Incoming money phrased with a debit verb: "Rahul paid you", "sent to your account".
    private val paidToMe = Regex(
        """\b(?:sent|paid|transferred)\s+(?:(?:to\s+)?you\b(?!r)|[^.;]{0,30}?\bto your (?:a/?c|acct|account|bank))""",
        RegexOption.IGNORE_CASE
    )

    // The company you paid is speaking: "We have received payment of Rs 649 for your Airtel number".
    private val billerSpeaking = Regex(
        """\bwe(?:'ve| have)?\s+(?:successfully\s+)?received\b|\breceived\s+your\b""", RegexOption.IGNORE_CASE
    )
    private val paymentReceived = Regex(
        """\bpayment\b.{0,80}?\breceived\b|\breceived\b.{0,20}?\bpayment\b""", RegexOption.IGNORE_CASE
    )
    private val intoMyAccount = Regex(
        """\b(?:in|into|to)\s+(?:your\s+)?(?:\w+\s+){0,3}?(?:a/?c|acct|account|wallet)\b""", RegexOption.IGNORE_CASE
    )

    private val balanceWord = Regex(
        """\b(?:bal|balance|limit|lmt|outstanding|o/s|due)\b""", RegexOption.IGNORE_CASE
    )
    private val sentenceBreak = Regex("""[.;!?]\s""")
    private val offerBefore = Regex("""\b(?:up\s?to|flat|extra|above|min(?:imum)?(?:\s+of)?)\s*$""", RegexOption.IGNORE_CASE)
    private val offerAfter = Regex("""^\s*(?:off|discount)\b""", RegexOption.IGNORE_CASE)

    private const val CASHBACK = """(?:cash\s?back|rewards?(?!\s+points?))"""
    private const val GOT_IT = "credited|received|added|earned|won|got"
    private val cashbackEarned = Regex(
        """\b$CASHBACK\b[^!?;]{0,60}?\b(?:$GOT_IT)\b|\b(?:$GOT_IT)\b[^!?;]{0,40}?\b$CASHBACK\b""",
        RegexOption.IGNORE_CASE
    )
    private val cashbackWord = Regex("""\b$CASHBACK\b""", RegexOption.IGNORE_CASE)

    // Everything from here on is boilerplate, and often holds a helpline number.
    private val footer = Regex(
        """\b(?:not (?:you|u|done by you)\b|if not\b|if (?:the |your |any )?(?:transaction|txn|payment|amount)\b|""" +
            """beware\b|never (?:share|asks?)\b|do not share\b|sms block\b|call \d|to (?:block|report|dispute)\b)""",
        RegexOption.IGNORE_CASE
    )

    private const val NAME = """([A-Za-z0-9@._&'*\- ]{2,40}?)"""
    private const val NAME_END =
        """(?=\s+(?:using|via|on|ref\w*|for|from|to|upi|through|with|dated|avl|avbl|bal|is|was|has|by|at|successfully|credited|debited|in\s+(?:your|a/?c|acct|account))\b|\s*[,;:()/₹!·•|]|\.(?:\s|$)|\s+-|\s*$)"""
    private val nameAfterTo = Regex("""\b(?:to|at|towards)\s+(?:vpa\s+)?$NAME$NAME_END""", RegexOption.IGNORE_CASE)
    private val nameAfterFrom = Regex("""\bfrom\s+(?:vpa\s+)?$NAME$NAME_END""", RegexOption.IGNORE_CASE)
    private val nameAfterBy = Regex("""\bby\s+(?:vpa\s+)?$NAME$NAME_END""", RegexOption.IGNORE_CASE)
    // Last resort: "Rs 99 debited for Spotify"
    private val nameAfterFor = Regex("""\bfor\s+$NAME$NAME_END""", RegexOption.IGNORE_CASE)
    // ICICI: "Acct XX123 debited for Rs 500.00 on 01-Dec-26; ZOMATO credited."
    private val nameBeforeCredited = Regex(""";\s*$NAME\s+credited\b""", RegexOption.IGNORE_CASE)
    private val nameBeforePaidYou = Regex(
        """(?:^|[.!:;·]\s*)$NAME\s+(?:·\s+)?(?:has\s+)?(?:sent|paid|transferred)\s+you\b""", RegexOption.IGNORE_CASE
    )

    private val notAName = Regex(
        """^(?:(?:your|ur|my|own|you|self|the|a/?c|acct|account|rs|inr|be|upi|neft|imps|rtgs|nach|ach|cheque|bank|date|card|linked|beneficiary|txn|transaction|payment|purchase)\b.*|[0-9.,\- ]+|a)$""",
        RegexOption.IGNORE_CASE
    )
    private val phoneNumber = Regex("""\b([6-9]\d{9})\b""") // Indian mobile numbers
    private val vpa = Regex("""([a-zA-Z0-9.\-_]{2,})@([a-zA-Z]{2,})""")
    private val companySuffix = Regex("""\b(?:pvt|ltd|limited|india|vpa)\b\.?""", RegexOption.IGNORE_CASE)

    private data class Amount(val value: Double, val start: Int, val end: Int)

    fun parse(rawText: String): ParsedResult {
        val text = tidy(rawText)
        // A real debit often ends with "never share your OTP" or "if the transaction failed...".
        val body = beforeFooter(text).takeIf { verb.containsMatchIn(it) } ?: text
        if (notAFinishedPayment.containsMatchIn(body)) return ParsedResult.NoMatch

        val amounts = findAmounts(text)
        if (amounts.isEmpty()) return ParsedResult.NoMatch

        // Same length as text, so positions found in one are valid in the other.
        val happened = verbThatDidNotHappen.replace(text) { " ".repeat(it.value.length) }
        val cashback = findCashback(happened, amounts)
        val candidates = amounts.filter { it != cashback }

        val action = verb.find(happened)
        val txnAmount = action?.let { found -> candidates.minByOrNull { distance(it, found.range) } }

        // A lone cashback message has a verb too ("credited"), but no second amount for it.
        if (cashback != null && (txnAmount == null || isCredit(happened, action))) {
            return ParsedResult.CashbackResult(cashback.value)
        }
        if (action == null || txnAmount == null) return ParsedResult.NoMatch

        if (isBillerReceipt(happened, action)) return ParsedResult.NoMatch

        val type = if (isCredit(happened, action)) TxnType.CREDIT else TxnType.DEBIT
        return ParsedResult.TxnResult(txnAmount.value, type, extractMerchant(text, type), cashback?.value)
    }

    private fun tidy(text: String) = text.replace(Regex("""\s+"""), " ").trim()

    private fun isCredit(text: String, action: MatchResult?): Boolean =
        action?.groups?.get(2) != null || paidToMe.containsMatchIn(text)

    /**
     * True when a biller, lender or card company confirms a payment the user made. The bank sends
     * its own message for the money leaving, so this one is skipped instead of counted as income.
     */
    private fun isBillerReceipt(text: String, action: MatchResult): Boolean {
        if (!action.value.equals("received", ignoreCase = true)) return false
        if (billerSpeaking.containsMatchIn(text)) return true
        val hasPayer = paidToMe.containsMatchIn(text) || firstRealName(text, nameAfterFrom) != null
        return paymentReceived.containsMatchIn(text) && !hasPayer && !intoMyAccount.containsMatchIn(text)
    }

    private fun beforeFooter(text: String): String {
        val start = footer.find(text)?.range?.first ?: return text
        return if (start > 0) text.substring(0, start) else text
    }

    private fun distance(amount: Amount, verb: IntRange): Int =
        max(max(amount.start - verb.last, verb.first - amount.end), 0)

    /** Every amount in the message that could be a payment, in reading order. */
    private fun findAmounts(text: String): List<Amount> {
        val matches = (currencyAmount.findAll(text) + bareAmount.findAll(text)).mapNotNull { match ->
            val group = match.groups[1] ?: return@mapNotNull null
            val value = group.value.replace(",", "").toDoubleOrNull() ?: return@mapNotNull null
            // A bare amount starts after its verb, so the verb is not counted as part of it.
            val start = if (match.value[0].lowercaseChar() in "ri₹") match.range.first else group.range.first
            Amount(value, start, match.range.last + 1)
        }.sortedBy { it.start }.toList()

        return matches.filterIndexed { i, amount ->
            val previousEnd = if (i == 0) 0 else matches[i - 1].end
            amount.value > 0 && !isBalance(text, previousEnd, amount) && !isOffer(text, amount)
        }
    }

    /** True for "Avl Bal Rs 10,500", "Avl Lmt: INR 40,000", "balance in A/c XX12 is Rs 900". */
    private fun isBalance(text: String, previousEnd: Int, amount: Amount): Boolean {
        var lead = text.substring(minOf(previousEnd, amount.start), amount.start)
        sentenceBreak.findAll(lead).lastOrNull()?.let { lead = lead.substring(it.range.last) }
        val word = balanceWord.findAll(lead).lastOrNull() ?: return false
        return !verb.containsMatchIn(lead.substring(word.range.last))
    }

    private fun isOffer(text: String, amount: Amount): Boolean =
        offerBefore.containsMatchIn(text.substring(0, amount.start)) ||
            offerAfter.containsMatchIn(text.substring(amount.end))

    /** The amount closest to the word "cashback", but only if the message says it was received. */
    private fun findCashback(text: String, amounts: List<Amount>): Amount? {
        val earned = cashbackEarned.find(text) ?: return null
        val word = cashbackWord.find(text, earned.range.first) ?: return null
        val nearest = amounts.minByOrNull { distance(it, word.range) } ?: return null
        return nearest.takeIf { distance(it, word.range) <= MAX_CASHBACK_GAP }
    }

    private const val MAX_CASHBACK_GAP = 25

    /** Pass [type] when it is known: the other party follows "to" in a debit and "from" in a credit. */
    fun extractMerchant(rawText: String, type: TxnType? = null): String {
        val text = beforeFooter(tidy(rawText))
        val patterns = if (type == TxnType.CREDIT) {
            listOf(nameBeforePaidYou, nameAfterFrom, nameAfterBy, nameAfterTo)
        } else {
            listOf(nameAfterTo, nameBeforeCredited, nameAfterFrom, nameAfterBy, nameAfterFor)
        }
        return patterns.firstNotNullOfOrNull { firstRealName(text, it) } ?: fallbackIdentifier(text)
    }

    private fun firstRealName(text: String, pattern: Regex): String? {
        var from = 0
        while (from < text.length) {
            val match = pattern.find(text, from) ?: return null
            cleanName(match.groupValues[1])?.let { return it }
            // Step inside the rejected match: "from your account to Zomato" still holds "to Zomato".
            from = match.range.first + 1
        }
        return null
    }

    private fun cleanName(raw: String): String? {
        val candidate = raw.trim()
        if (phoneNumber.matches(candidate)) return candidate
        if (notAName.matches(candidate)) return null
        // "zomato@icici" -> "zomato"
        val name = candidate.substringBefore("@")
            .replace(companySuffix, "")
            .trim(' ', '.', '-', '*', '_')
        return name.takeIf { it.length >= 2 }?.replaceFirstChar { it.uppercase() }
    }

    /** Tries a VPA, then a phone number, found anywhere in the message, before giving up. A real
     * identifier here is what makes vendor renaming apply to one sender instead of merging every
     * unrecognized message together. */
    private fun fallbackIdentifier(text: String): String =
        vpa.find(text)?.groupValues?.get(1)?.replaceFirstChar { it.uppercase() }
            ?: phoneNumber.find(text)?.groupValues?.get(1)
            ?: UNKNOWN

    fun categoryFor(merchant: String): String = MerchantCategorizer.categorize(merchant)
}
