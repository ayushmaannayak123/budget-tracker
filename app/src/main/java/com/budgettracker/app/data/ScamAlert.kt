package com.budgettracker.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "scam_alerts")
data class ScamAlert(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val messageText: String,
    val riskScore: Float,
    val riskLevel: String,       // "LOW" / "MEDIUM" / "HIGH"
    val matchedSignals: String,  // signals joined with "|" for storage simplicity
    val sourceApp: String,
    val timestamp: Long,
    val origin: String,          // "SMS" or "NOTIFICATION"
    val reviewed: Boolean = false,
    val userFeedback: String? = null // null, "confirmed_scam", or "false_positive"
)
