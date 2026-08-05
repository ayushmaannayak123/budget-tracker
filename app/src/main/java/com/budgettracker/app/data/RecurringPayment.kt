package com.budgettracker.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "recurring_payments")
data class RecurringPayment(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,               // e.g. "Rent", "Milkman", "Driver salary"
    val amount: Double,
    val category: String,
    val paymentMethod: String = "Cash",
    val dayOfMonth: Int,            // 1-28, kept safe across all month lengths
    val active: Boolean = true,
    val lastLoggedYearMonth: String? = null // "2026-07", prevents double-logging in a month
)
