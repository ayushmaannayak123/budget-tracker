package com.budgettracker.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "cashback_entries")
data class CashbackEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val amount: Double,
    val sourceApp: String,     // "Google Pay", "PhonePe", "Paytm", etc.
    val rawText: String,
    val timestamp: Long
)
