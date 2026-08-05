package com.budgettracker.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class TxnType { DEBIT, CREDIT }

@Entity(tableName = "transactions")
data class Transaction(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val type: TxnType,
    val merchant: String,          // e.g. "Zomato", "Swiggy", "Unknown"
    val category: String,          // e.g. "Food & Dining", "Travel", "Entertainment"
    val sourceApp: String,         // which UPI/bank app the alert came from, e.g. "Google Pay", "PhonePe", "HDFC Bank"
    val rawText: String,           // original SMS/notification text, kept for debugging/re-parsing
    val timestamp: Long,           // epoch millis
    val origin: String,            // "SMS" or "NOTIFICATION" or "MANUAL"

    // --- Optional-feature fields below. Always present in the schema, but only ever
    // populated/shown when the corresponding feature toggle is on in Settings. ---
    val note: String? = null,                  // free-text note, only used if "Notes" is enabled
    val isShared: Boolean = false,              // only used if "Split expenses" is enabled
    val sharedWith: String? = null,
    val splitAmountOwedToMe: Double? = null,

    // Soft-delete: null means active/visible everywhere as normal. Non-null means the
    // transaction was moved to the Bin at that epoch-millis timestamp -- it's excluded from
    // every list/aggregate query (see TransactionDao) but kept in the database so it can be
    // restored or permanently erased later from the Bin screen.
    val deletedAt: Long? = null
)
