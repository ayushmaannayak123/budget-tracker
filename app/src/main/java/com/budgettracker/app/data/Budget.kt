package com.budgettracker.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "budgets")
data class Budget(
    @PrimaryKey val category: String,   // "Overall", "Food & Dining", "Travel", etc.
    val monthlyLimit: Double,
    val alertThresholdPercent: Int = 80 // warn at 80% used by default
)
