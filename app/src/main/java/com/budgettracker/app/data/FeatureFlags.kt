package com.budgettracker.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.mutableStateOf

/**
 * Every "fancy" feature added on top of the core app (tracking, budgets, alerts, dashboard,
 * summary, app-wise spend, cashback) lives behind a flag here. Most default OFF; a handful that
 * proved broadly useful (spending projection, month comparison, search, notes) default ON. The
 * core functionality never depends on any of these being on or off.
 *
 * Backed by SharedPreferences so choices persist across app restarts. Uses Compose
 * mutableStateOf so toggles in SettingsScreen recompose immediately anywhere they're read.
 */
object FeatureFlags {
    private const val PREFS = "feature_flags"

    val subscriptionDetector = mutableStateOf(false)   // 1. recurring/subscription detection
    val spendingProjection = mutableStateOf(true)      // 2. "days left at this rate" projection
    val monthComparison = mutableStateOf(true)         // 3. month-over-month comparison
    val csvExport = mutableStateOf(false)              // 4. CSV export
    val searchFilter = mutableStateOf(true)            // 5. search/filter transactions
    val splitExpense = mutableStateOf(false)           // 6. split/shared expense tracking
    val homeWidget = mutableStateOf(false)             // 7. home screen widget updates
    val transactionNotes = mutableStateOf(true)        // 8. notes/tags on transactions
    val dailyLimit = mutableStateOf(false)             // 9. daily spending limit
    val encryptedBackup = mutableStateOf(false)        // 10. encrypted backup/restore

    val customCategorization = mutableStateOf(false)     // 11. editable merchant->category rules
    val savingsGoals = mutableStateOf(false)             // 12. savings goal tracking
    val spendingHeatmap = mutableStateOf(true)           // 13. daily spend calendar heatmap
    val dailySummaryNotification = mutableStateOf(false) // 14. once-a-day spend summary notification
    val scamDetector = mutableStateOf(true)              // 15. multilingual scam detector (default ON — safety-relevant)
    val scamDetectorAllApps = mutableStateOf(false)       // 15b. scan ALL app notifications, not just finance apps
    val recurringPayments = mutableStateOf(false)         // 16. auto-logging recurring cash/manual payments
    val amountThresholdFilter = mutableStateOf(false)      // 17. only count transactions below a set amount
    val netExpensesView = mutableStateOf(true)              // 18. Net (credit - debit) section on Summary

    // Amount threshold filter needs one extra numeric value alongside its toggle.
    val amountThresholdValue = mutableStateOf(5000.0)

    // Daily limit needs one extra numeric value alongside its toggle.
    val dailyLimitAmount = mutableStateOf(0.0)

    private lateinit var prefs: SharedPreferences
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        load()
        initialized = true
    }

    private fun load() {
        subscriptionDetector.value = prefs.getBoolean("subscriptionDetector", false)
        spendingProjection.value = prefs.getBoolean("spendingProjection", true)
        monthComparison.value = prefs.getBoolean("monthComparison", true)
        csvExport.value = prefs.getBoolean("csvExport", false)
        searchFilter.value = prefs.getBoolean("searchFilter", true)
        splitExpense.value = prefs.getBoolean("splitExpense", false)
        homeWidget.value = prefs.getBoolean("homeWidget", false)
        transactionNotes.value = prefs.getBoolean("transactionNotes", true)
        dailyLimit.value = prefs.getBoolean("dailyLimit", false)
        encryptedBackup.value = prefs.getBoolean("encryptedBackup", false)
        customCategorization.value = prefs.getBoolean("customCategorization", false)
        savingsGoals.value = prefs.getBoolean("savingsGoals", false)
        spendingHeatmap.value = prefs.getBoolean("spendingHeatmap", true)
        dailySummaryNotification.value = prefs.getBoolean("dailySummaryNotification", false)
        scamDetector.value = prefs.getBoolean("scamDetector", true)
        scamDetectorAllApps.value = prefs.getBoolean("scamDetectorAllApps", false)
        recurringPayments.value = prefs.getBoolean("recurringPayments", false)
        amountThresholdFilter.value = prefs.getBoolean("amountThresholdFilter", false)
        netExpensesView.value = prefs.getBoolean("netExpensesView", true)
        amountThresholdValue.value = prefs.getFloat("amountThresholdValue", 5000f).toDouble()
        dailyLimitAmount.value = prefs.getFloat("dailyLimitAmount", 0f).toDouble()
    }

    /** Every setting the person has changed, for the encrypted backup. */
    fun snapshot(): Map<String, Any> =
        prefs.all.mapNotNull { (key, value) -> value?.let { key to it } }.toMap()

    fun restore(settings: Map<String, Any>) {
        val editor = prefs.edit()
        settings.forEach { (key, value) ->
            when (value) {
                is Boolean -> editor.putBoolean(key, value)
                is Number -> editor.putFloat(key, value.toFloat()) // amounts are the only numbers here
            }
        }
        editor.apply()
        load()
    }

    fun setBool(key: String, state: androidx.compose.runtime.MutableState<Boolean>, value: Boolean) {
        state.value = value
        prefs.edit().putBoolean(key, value).apply()
    }

    fun setDailyLimitAmount(value: Double) {
        dailyLimitAmount.value = value
        prefs.edit().putFloat("dailyLimitAmount", value.toFloat()).apply()
    }

    fun setAmountThresholdValue(value: Double) {
        amountThresholdValue.value = value
        prefs.edit().putFloat("amountThresholdValue", value.toFloat()).apply()
    }
}
