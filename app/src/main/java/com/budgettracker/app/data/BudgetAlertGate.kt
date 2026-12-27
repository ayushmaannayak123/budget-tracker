package com.budgettracker.app.data

import android.content.Context
import org.json.JSONObject

/**
 * Lets each budget alert through once per level: once when it nears the limit and once when it
 * passes it. Without this, every purchase after the threshold and every background check would
 * alert again. A new month (or day, for the daily limit) starts fresh.
 */
object BudgetAlertGate {
    private const val PREFS = "budget_alert_levels"
    private const val KEY = "sent"
    private const val NEAR_LIMIT = 1
    private const val OVER_LIMIT = 2

    data class Decision(val toShow: List<BudgetAlert>, val sent: Map<String, String>)

    /**
     * [active] is every budget over its threshold right now. Budgets that dropped back under
     * (a deleted transaction, a raised limit) are forgotten, so crossing again alerts again.
     */
    fun decide(active: List<BudgetAlert>, sent: Map<String, String>, periodOf: (BudgetAlert) -> String): Decision {
        val toShow = mutableListOf<BudgetAlert>()
        val updated = mutableMapOf<String, String>()
        for (alert in active) {
            val level = if (alert.percentUsed >= 100) OVER_LIMIT else NEAR_LIMIT
            val period = periodOf(alert)
            val lastLevel = sent[alert.category]
                ?.takeIf { it.substringBefore('|') == period }
                ?.substringAfter('|')?.toIntOrNull() ?: 0
            if (level > lastLevel) toShow.add(alert)
            updated[alert.category] = "$period|$level"
        }
        return Decision(toShow, updated)
    }

    @Synchronized
    fun newAlerts(context: Context, active: List<BudgetAlert>): List<BudgetAlert> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val decision = decide(active, read(prefs.getString(KEY, null))) { alert ->
            val pattern = if (alert.isDaily) "yyyy-MM-dd" else "yyyy-MM"
            java.text.SimpleDateFormat(pattern, java.util.Locale.US).format(java.util.Date())
        }
        prefs.edit().putString(KEY, JSONObject(decision.sent).toString()).apply()
        return decision.toShow
    }

    private fun read(raw: String?): Map<String, String> {
        if (raw == null) return emptyMap()
        val json = JSONObject(raw)
        return json.keys().asSequence().associateWith { json.getString(it) }
    }
}
