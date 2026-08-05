package com.budgettracker.app.util

object SourceAppMapper {

    private val packageNameMap = mapOf(
        "com.google.android.apps.nbu.paisa.user" to "Google Pay",
        "com.phonepe.app" to "PhonePe",
        "net.one97.paytm" to "Paytm",
        "in.org.npci.upiapp" to "BHIM",
        "in.amazon.mShop.android.shopping" to "Amazon Pay",
        "com.whatsapp" to "WhatsApp Pay",
        "com.csam.icici.bank.imobile" to "ICICI iMobile",
        "com.sbi.upi" to "SBI Pay",
        "com.snapwork.hdfc" to "HDFC Bank"
    )

    fun fromPackageName(pkg: String): String = packageNameMap[pkg] ?: pkg

    /**
     * Bank SMS come from short alphanumeric sender IDs like "HDFCBK", "ICICIB", "VM-HDFCBK", etc.
     * We do a loose match to give a friendlier label; unmatched senders fall back to the raw
     * sender ID so nothing is silently dropped.
     */
    fun fromSmsSender(sender: String): String {
        val s = sender.uppercase()
        return when {
            s.contains("HDFC") -> "HDFC Bank"
            s.contains("ICICI") -> "ICICI Bank"
            s.contains("SBI") -> "SBI"
            s.contains("AXIS") -> "Axis Bank"
            s.contains("KOTAK") -> "Kotak Bank"
            s.contains("PAYTM") -> "Paytm"
            s.contains("GPAY") || s.contains("GOOGLEPAY") -> "Google Pay"
            s.contains("PHONEPE") -> "PhonePe"
            s.contains("BHIM") -> "BHIM"
            else -> sender
        }
    }
}
