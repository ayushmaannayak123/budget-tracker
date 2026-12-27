package com.budgettracker.app.capture

/**
 * Decides whether an SMS sender could be a bank or payment app. Banks in India must send from a
 * registered header such as "VM-HDFCBK-S", never from a normal mobile number, so a friend texting
 * "I sent you Rs 500" should not become a transaction.
 */
object SmsSender {
    // Headers can end in a type set by TRAI: -S service, -T transactional, -G government, -P promotional.
    private const val PROMOTIONAL_SUFFIX = "-P"
    private const val LONGEST_SHORT_CODE = 8

    fun canSendTransactions(sender: String): Boolean {
        val id = sender.trim().uppercase()
        if (id.endsWith(PROMOTIONAL_SUFFIX)) return false
        if (id.any { it.isLetter() }) return true
        val digits = id.count { it.isDigit() }
        return !id.startsWith("+") && digits in 1..LONGEST_SHORT_CODE
    }
}
