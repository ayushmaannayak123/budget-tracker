package com.budgettracker.app.data

import android.content.Context
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import androidx.room.withTransaction
import com.budgettracker.app.capture.DuplicateDetector
import com.budgettracker.app.capture.TransactionParser
import com.budgettracker.app.util.BackupData
import java.util.Calendar

class Repository(context: Context) {
    private val db = AppDatabase.getInstance(context)
    private val txnDao = db.transactionDao()
    private val budgetDao = db.budgetDao()
    private val cashbackDao = db.cashbackDao()
    private val savingsGoalDao = db.savingsGoalDao()
    private val scamAlertDao = db.scamAlertDao()
    private val recurringPaymentDao = db.recurringPaymentDao()

    fun allTransactions() = txnDao.getAll()
    fun allBudgets() = budgetDao.getAll()
    fun cashbackByApp(sinceEpochMillis: Long = startOfMonth()) = cashbackDao.getCashbackByApp(sinceEpochMillis)
    fun allCashback() = cashbackDao.getAll()
    fun allSavingsGoals() = savingsGoalDao.getAll()
    fun allScamAlerts() = scamAlertDao.getAll()
    fun unreviewedScamAlertCount() = scamAlertDao.getUnreviewedCount()
    fun allRecurringPayments() = recurringPaymentDao.getAll()

    suspend fun addTransaction(txn: Transaction) = txnDao.insert(txn)

    /**
     * Stores an auto-captured payment unless it repeats one already stored (bank SMS plus app
     * notification, or a reposted notification). Returns true if it was new.
     */
    suspend fun addCapturedTransaction(txn: Transaction): Boolean = captureLock.withLock {
        val recent = txnDao.getCapturedSince(
            txn.amount, txn.type, txn.timestamp - DuplicateDetector.SAME_REFERENCE_WINDOW_MS
        )
        val duplicate = DuplicateDetector.findDuplicate(txn, recent)
        if (duplicate == null) {
            txnDao.insert(txn)
        } else {
            val merged = DuplicateDetector.merge(duplicate, txn)
            if (merged != duplicate) txnDao.update(merged)
        }
        duplicate == null
    }

    /** Skips cashback already recorded from another message in the last few minutes. */
    suspend fun addCapturedCashback(entry: CashbackEntry) = captureLock.withLock {
        if (cashbackDao.countSince(entry.amount, entry.timestamp - REPEAT_WINDOW_MS) == 0) {
            cashbackDao.insert(entry)
        }
    }

    /** Returns the new alert's id, or null if the same message was already flagged moments ago. */
    suspend fun addCapturedScamAlert(alert: ScamAlert): Long? = captureLock.withLock {
        if (scamAlertDao.countSince(alert.messageText, alert.timestamp - REPEAT_WINDOW_MS) > 0) null
        else scamAlertDao.insert(alert)
    }

    suspend fun updateTransaction(txn: Transaction) = txnDao.update(txn)

    /** Moves a transaction to the Bin (soft delete) rather than erasing it -- it disappears
     * from every list/total immediately, but can be restored from the Bin screen later. */
    suspend fun deleteTransaction(id: Long) = txnDao.softDelete(id, System.currentTimeMillis())

    /** Bin contents, most-recently-deleted first. */
    fun deletedTransactions() = txnDao.getDeleted()

    /** Brings a transaction back out of the Bin. */
    suspend fun restoreTransaction(id: Long) = txnDao.restore(id)

    /** Permanently erases one transaction from the Bin. Cannot be undone. */
    suspend fun permanentlyDeleteTransaction(id: Long) = txnDao.delete(id)

    /** Permanently erases everything currently in the Bin. Cannot be undone. */
    suspend fun emptyBin() = txnDao.emptyBin()
    suspend fun addCashback(entry: CashbackEntry) = cashbackDao.insert(entry)
    suspend fun setBudget(budget: Budget) = budgetDao.upsert(budget)
    suspend fun deleteBudget(category: String) = budgetDao.delete(category)

    /**
     * Feature 17 (Amount threshold filter, opt-in): reacts to both new transactions AND the
     * threshold setting changing, via combine() -- this is what lets Dashboard/Summary/App-wise
     * update live the moment the threshold is toggled or edited in Settings, without needing to
     * recreate the Flow from the Compose side.
     */
    private fun thresholdFlow(): Flow<Pair<Boolean, Double>> =
        combine(
            snapshotFlow { FeatureFlags.amountThresholdFilter.value },
            snapshotFlow { FeatureFlags.amountThresholdValue.value }
        ) { enabled, value -> enabled to value }

    /** By category, DEBIT only, for the given period. Reactive to threshold changes. */
    fun categorySpend(sinceEpochMillis: Long = startOfMonth(), untilEpochMillis: Long? = null): Flow<List<CategorySpend>> =
        combine(txnDao.getAll(), thresholdFlow()) { transactions, (enabled, value) ->
            val filtered = TxnAggregator.applyFilter(transactions, sinceEpochMillis, untilEpochMillis, enabled, value)
            TxnAggregator.categorySpend(filtered)
        }

    /** By merchant, DEBIT only, for the given period. Reactive to threshold changes. */
    fun appWiseSpend(sinceEpochMillis: Long = startOfMonth()): Flow<List<MerchantSpend>> =
        combine(txnDao.getAll(), thresholdFlow()) { transactions, (enabled, value) ->
            val filtered = TxnAggregator.applyFilter(transactions, sinceEpochMillis, null, enabled, value)
            TxnAggregator.appWiseSpend(filtered)
        }

    /**
     * Feature 18 (Net expenses view, opt-in): money in vs money out vs net, for the given
     * period. Respects the same amount threshold filter as everything else.
     */
    fun netTotals(sinceEpochMillis: Long = startOfMonth()): Flow<NetTotals> =
        combine(txnDao.getAll(), thresholdFlow()) { transactions, (enabled, value) ->
            val filtered = TxnAggregator.applyFilter(transactions, sinceEpochMillis, null, enabled, value)
            TxnAggregator.totals(filtered)
        }

    /** Feature 12 (Savings goals, opt-in). */
    suspend fun saveSavingsGoal(goal: SavingsGoal) = savingsGoalDao.upsert(goal)
    suspend fun updateSavingsGoal(goal: SavingsGoal) = savingsGoalDao.update(goal)
    suspend fun deleteSavingsGoal(id: Long) = savingsGoalDao.delete(id)

    /** Scam detector. */
    suspend fun addScamAlert(alert: ScamAlert) = scamAlertDao.insert(alert)
    suspend fun updateScamAlert(alert: ScamAlert) = scamAlertDao.update(alert)
    suspend fun deleteScamAlert(id: Long) = scamAlertDao.delete(id)
    suspend fun reviewedScamAlertsSnapshot(): List<ScamAlert> = scamAlertDao.getAll().first().filter { it.reviewed }

    /** Recurring payments (opt-in). */
    suspend fun saveRecurringPayment(payment: RecurringPayment) = recurringPaymentDao.upsert(payment)
    suspend fun updateRecurringPayment(payment: RecurringPayment) = recurringPaymentDao.update(payment)
    suspend fun deleteRecurringPayment(id: Long) = recurringPaymentDao.delete(id)

    private fun currentYearMonth(): String {
        val cal = Calendar.getInstance()
        return "%04d-%02d".format(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
    }

    /** Logs a recurring payment as a real transaction right now, regardless of day-of-month,
     * and marks it logged for the current month (used by the "Log now" button). */
    suspend fun logRecurringPaymentNow(payment: RecurringPayment) {
        txnDao.insert(
            Transaction(
                amount = payment.amount,
                type = TxnType.DEBIT,
                merchant = payment.name,
                category = payment.category,
                sourceApp = payment.paymentMethod,
                rawText = "Recurring payment: ${payment.name}",
                timestamp = System.currentTimeMillis(),
                origin = "RECURRING"
            )
        )
        recurringPaymentDao.update(payment.copy(lastLoggedYearMonth = currentYearMonth()))
    }

    /**
     * Called periodically (see BudgetCheckWorker). Logs any active recurring payment whose
     * scheduled day has arrived (or passed) this month and hasn't already been logged this
     * month, so a payment isn't missed even if the phone was off exactly on the scheduled day.
     */
    suspend fun checkAndLogDuePayments() {
        val today = Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
        val thisMonth = currentYearMonth()
        val due = recurringPaymentDao.getActiveOnce().filter {
            it.lastLoggedYearMonth != thisMonth && today >= it.dayOfMonth
        }
        due.forEach { logRecurringPaymentNow(it) }
    }

    /** Feature 13 (Heatmap, opt-in): daily spend totals for the current month, keyed "yyyy-MM-dd".
     * Respects the amount threshold filter. */
    suspend fun dailySpendThisMonth(): List<DaySpend> {
        val (enabled, value) = currentThresholdSnapshot()
        val filtered = TxnAggregator.applyFilter(allTransactionsSnapshot(), startOfMonth(), null, enabled, value)
        return TxnAggregator.dailySpend(filtered)
    }

    /** Feature 14 (Daily summary notification, opt-in): (amount spent today, number of transactions). */
    suspend fun todaySpendSummary(): Pair<Double, Int> {
        val (enabled, value) = currentThresholdSnapshot()
        val filtered = TxnAggregator.applyFilter(allTransactionsSnapshot(), startOfDay(), null, enabled, value)
        val debits = filtered.filter { it.type == TxnType.DEBIT }
        return debits.sumOf { it.amount } to debits.size
    }

    /**
     * Feature 1 (Subscription detector, opt-in): groups debits from the last ~95 days by
     * merchant, and flags any merchant appearing 2+ times with a consistent amount (within 15%)
     * as a likely recurring/subscription payment. Respects the amount threshold filter.
     */
    suspend fun detectRecurringMerchants(): List<RecurringMerchant> {
        val since = System.currentTimeMillis() - (95L * 24 * 60 * 60 * 1000)
        val (enabled, value) = currentThresholdSnapshot()
        val filtered = TxnAggregator.applyFilter(allTransactionsSnapshot(), since, null, enabled, value)
        val txns = filtered.filter { it.type == TxnType.DEBIT }
        return txns.groupBy { it.merchant }
            .filter { it.value.size >= 2 }
            .mapNotNull { (merchant, list) ->
                val amounts = list.map { it.amount }
                val avg = amounts.average()
                val consistent = avg > 0 && amounts.all { kotlin.math.abs(it - avg) / avg <= 0.15 }
                if (consistent) RecurringMerchant(merchant, avg, list.size) else null
            }
            .sortedByDescending { it.averageAmount * it.occurrences }
    }

    /**
     * Feature 3 (Month-over-month comparison, opt-in): category spend for the previous
     * calendar month, to compare against the current month's categorySpend(). Respects the
     * amount threshold filter.
     */
    suspend fun previousMonthCategorySpend(): List<CategorySpend> {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0); cal.set(Calendar.MILLISECOND, 0)
        val thisMonthStart = cal.timeInMillis
        cal.add(Calendar.MONTH, -1)
        val lastMonthStart = cal.timeInMillis

        val (enabled, value) = currentThresholdSnapshot()
        val filtered = TxnAggregator.applyFilter(allTransactionsSnapshot(), lastMonthStart, thisMonthStart, enabled, value)
        return TxnAggregator.categorySpend(filtered)
    }

    /** Feature 6 (Split expenses, opt-in): total currently outstanding that others owe you. */
    suspend fun totalOwedToMe(): Double = txnDao.getTotalOwedToMe()

    /**
     * Re-parses the stored raw SMS/notification text for any transaction still tagged with the
     * generic "Unknown" identifier, using the current parser -- which may now extract a real
     * VPA/phone number that an earlier, weaker version of the parser missed. This fixes vendor
     * renaming for historical data without needing to manually edit each transaction: once a
     * transaction has a real identifier instead of "Unknown", renaming it correctly applies
     * only to that specific sender going forward. Returns how many were updated.
     */
    suspend fun reidentifyUnknownVendors(): Int {
        val unknowns = allTransactionsSnapshot().filter {
            it.merchant.equals("Unknown", ignoreCase = true) &&
                (it.origin == "SMS" || it.origin == "NOTIFICATION") &&
                it.rawText.isNotBlank()
        }
        var updated = 0
        for (txn in unknowns) {
            val newIdentifier = TransactionParser.extractMerchant(txn.rawText, txn.type)
            if (!newIdentifier.equals("Unknown", ignoreCase = true) && newIdentifier != txn.merchant) {
                txnDao.update(
                    txn.copy(
                        merchant = newIdentifier,
                        category = TransactionParser.categoryFor(newIdentifier)
                    )
                )
                updated++
            }
        }
        return updated
    }

    // One-off snapshots (not reactive Flows) used by CSV export, encrypted backup, and the
    // suspend-based aggregation helpers above.
    suspend fun allTransactionsSnapshot(): List<Transaction> = txnDao.getAll().first()
    suspend fun allBudgetsSnapshot(): List<Budget> = budgetDao.getAll().first()
    suspend fun allCashbackSnapshot(): List<CashbackEntry> = cashbackDao.getAll().first()

    private fun currentThresholdSnapshot(): Pair<Boolean, Double> =
        FeatureFlags.amountThresholdFilter.value to FeatureFlags.amountThresholdValue.value

    /** Feature 10 (Encrypted backup, opt-in): everything the app stores, including the Bin. */
    suspend fun backupSnapshot() = BackupData(
        transactions = allTransactionsSnapshot() + txnDao.getDeleted().first(),
        budgets = allBudgetsSnapshot(),
        cashback = allCashbackSnapshot(),
        savingsGoals = savingsGoalDao.getAll().first(),
        recurringPayments = recurringPaymentDao.getAll().first(),
        scamAlerts = scamAlertDao.getAll().first(),
        categoryRules = CategoryRules.rules.toList(),
        vendorAliases = VendorAliases.aliases.toMap(),
        settings = FeatureFlags.snapshot()
    )

    /**
     * Adds everything from a decrypted backup. Rows that are already here are skipped, so
     * restoring twice is safe. The database part either finishes completely or changes nothing.
     */
    suspend fun restoreBackup(data: BackupData) {
        val current = backupSnapshot()
        db.withTransaction {
            newRows(data.transactions, current.transactions) { it.copy(id = 0, deletedAt = null) }
                .forEach { txnDao.insert(it.copy(id = 0)) }
            data.budgets.forEach { budgetDao.upsert(it) }
            newRows(data.cashback, current.cashback) { it.copy(id = 0) }
                .forEach { cashbackDao.insert(it.copy(id = 0)) }
            newRows(data.savingsGoals, current.savingsGoals) { it.name to it.targetAmount }
                .forEach { savingsGoalDao.upsert(it.copy(id = 0)) }
            newRows(data.recurringPayments, current.recurringPayments) { Triple(it.name, it.amount, it.dayOfMonth) }
                .forEach { recurringPaymentDao.upsert(it.copy(id = 0)) }
            newRows(data.scamAlerts, current.scamAlerts) { it.messageText to it.timestamp }
                .forEach { scamAlertDao.insert(it.copy(id = 0)) }
        }
        data.categoryRules.forEach { CategoryRules.addRule(it.keyword, it.category) }
        data.vendorAliases.forEach { (identifier, name) -> VendorAliases.setAlias(identifier, name) }
        FeatureFlags.restore(data.settings)
    }

    private fun <T, K> newRows(incoming: List<T>, existing: List<T>, key: (T) -> K): List<T> {
        val known = existing.mapTo(HashSet(), key)
        return incoming.filter { key(it) !in known }
    }

    /**
     * Returns a list of (category, percentUsed) pairs for any budget that has crossed
     * its alert threshold this month. Called after every new transaction and periodically
     * from BudgetCheckWorker. Also checks the daily limit if that optional feature is on.
     * Respects the amount threshold filter, so budgets track the same "final amount" shown
     * everywhere else.
     */
    suspend fun checkBudgetAlerts(): List<BudgetAlert> {
        val since = startOfMonth()
        val (thresholdEnabled, thresholdValue) = currentThresholdSnapshot()
        val monthFiltered = TxnAggregator.applyFilter(allTransactionsSnapshot(), since, null, thresholdEnabled, thresholdValue)
        val monthTotals = TxnAggregator.totals(monthFiltered)

        val alerts = mutableListOf<BudgetAlert>()
        val budgets = budgetDaoSnapshot()
        for (budget in budgets) {
            val spent = if (budget.category == "Overall") {
                monthTotals.debitTotal
            } else {
                TxnAggregator.categoryTotal(monthFiltered, budget.category)
            }
            if (budget.monthlyLimit <= 0) continue
            val percentUsed = (spent / budget.monthlyLimit * 100).toInt()
            if (percentUsed >= budget.alertThresholdPercent) {
                alerts.add(BudgetAlert(budget.category, spent, budget.monthlyLimit, percentUsed))
            }
        }

        // Feature 9 (Daily limit, opt-in) — separate from the monthly budgets above.
        if (FeatureFlags.dailyLimit.value && FeatureFlags.dailyLimitAmount.value > 0) {
            val dayFiltered = TxnAggregator.applyFilter(allTransactionsSnapshot(), startOfDay(), null, thresholdEnabled, thresholdValue)
            val spentToday = TxnAggregator.totals(dayFiltered).debitTotal
            val limit = FeatureFlags.dailyLimitAmount.value
            val percentUsed = (spentToday / limit * 100).toInt()
            if (percentUsed >= 80) {
                alerts.add(BudgetAlert("Daily", spentToday, limit, percentUsed, isDaily = true))
            }
        }

        return alerts
    }

    private suspend fun budgetDaoSnapshot(): List<Budget> {
        return budgetDao.getAll().first()
    }

    companion object {
        private const val REPEAT_WINDOW_MS = 10 * 60 * 1000L

        // The SMS and the notification for one payment can arrive together. Checking and
        // inserting under one lock stops both from finding the table empty.
        private val captureLock = Mutex()

        fun startOfDay(): Long {
            val cal = Calendar.getInstance()
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }

        fun startOfWeek(): Long {
            val cal = Calendar.getInstance()
            cal.firstDayOfWeek = Calendar.MONDAY
            cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }

        fun startOfMonth(): Long {
            val cal = Calendar.getInstance()
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }

        fun startOfYear(): Long {
            val cal = Calendar.getInstance()
            cal.set(Calendar.DAY_OF_YEAR, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            return cal.timeInMillis
        }
    }
}

enum class SummaryPeriod(val label: String) { DAY("Today"), WEEK("This Week"), MONTH("This Month"), YEAR("This Year") }

fun SummaryPeriod.sinceEpochMillis(): Long = when (this) {
    SummaryPeriod.DAY -> Repository.startOfDay()
    SummaryPeriod.WEEK -> Repository.startOfWeek()
    SummaryPeriod.MONTH -> Repository.startOfMonth()
    SummaryPeriod.YEAR -> Repository.startOfYear()
}

data class BudgetAlert(
    val category: String,
    val spent: Double,
    val limit: Double,
    val percentUsed: Int,
    val isDaily: Boolean = false
)

data class RecurringMerchant(
    val merchant: String,
    val averageAmount: Double,
    val occurrences: Int
)
