package com.budgettracker.app.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class NetTotals(val debitTotal: Double, val creditTotal: Double, val net: Double)

/**
 * Centralizes spend/income aggregation so the "amount threshold filter" (feature request:
 * only count transactions below a user-set ceiling) and the credit/debit split for the Net
 * Expenses view are computed identically everywhere -- Dashboard, Summary, budgets, app-wise --
 * rather than each screen/query reimplementing the filter slightly differently.
 */
object TxnAggregator {

    fun applyFilter(
        transactions: List<Transaction>,
        sinceEpochMillis: Long,
        untilEpochMillis: Long? = null,
        thresholdEnabled: Boolean,
        thresholdValue: Double
    ): List<Transaction> {
        return transactions.filter { txn ->
            txn.timestamp >= sinceEpochMillis &&
                (untilEpochMillis == null || txn.timestamp < untilEpochMillis) &&
                (!thresholdEnabled || thresholdValue <= 0 || txn.amount < thresholdValue)
        }
    }

    fun categorySpend(filtered: List<Transaction>): List<CategorySpend> =
        filtered.filter { it.type == TxnType.DEBIT }
            .groupBy { it.category }
            .map { (category, txns) -> CategorySpend(category, txns.sumOf { it.amount }) }
            .sortedByDescending { it.total }

    fun appWiseSpend(filtered: List<Transaction>): List<MerchantSpend> =
        filtered.filter { it.type == TxnType.DEBIT }
            .groupBy { it.merchant }
            .map { (merchant, txns) -> MerchantSpend(merchant, txns.sumOf { it.amount }, txns.size) }
            .sortedByDescending { it.total }

    fun totals(filtered: List<Transaction>): NetTotals {
        val debit = filtered.filter { it.type == TxnType.DEBIT }.sumOf { it.amount }
        val credit = filtered.filter { it.type == TxnType.CREDIT }.sumOf { it.amount }
        return NetTotals(debit, credit, debit - credit)
    }

    fun dailySpend(filtered: List<Transaction>): List<DaySpend> {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        return filtered.filter { it.type == TxnType.DEBIT }
            .groupBy { fmt.format(Date(it.timestamp)) }
            .map { (day, txns) -> DaySpend(day, txns.sumOf { it.amount }) }
    }

    fun categoryTotal(filtered: List<Transaction>, category: String): Double =
        filtered.filter { it.type == TxnType.DEBIT && it.category == category }.sumOf { it.amount }
}
