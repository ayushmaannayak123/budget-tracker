package com.budgettracker.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class MerchantSpend(val merchant: String, val total: Double, val count: Int)
data class CategorySpend(val category: String, val total: Double)
data class DaySpend(val day: String, val total: Double)

@Dao
interface TransactionDao {

    @Insert
    suspend fun insert(transaction: Transaction): Long

    @androidx.room.Update
    suspend fun update(transaction: Transaction)

    /** Permanently erases a row. Only ever called from the Bin ("Delete forever"), never from
     * the main Transactions screen -- everyday deletes go through [softDelete] instead so they
     * land in the Bin and can be undone. */
    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun delete(id: Long)

    /** Moves a transaction to the Bin by stamping deletedAt instead of removing the row. */
    @Query("UPDATE transactions SET deletedAt = :deletedAt WHERE id = :id")
    suspend fun softDelete(id: Long, deletedAt: Long)

    /** Brings a transaction back out of the Bin. */
    @Query("UPDATE transactions SET deletedAt = NULL WHERE id = :id")
    suspend fun restore(id: Long)

    /** Permanently erases every transaction currently in the Bin ("Empty bin"). */
    @Query("DELETE FROM transactions WHERE deletedAt IS NOT NULL")
    suspend fun emptyBin()

    @Query("SELECT * FROM transactions WHERE deletedAt IS NULL ORDER BY timestamp DESC")
    fun getAll(): Flow<List<Transaction>>

    /** Auto-captured rows that could be the same payment. Includes the Bin on purpose: if you
     * delete a payment, its second message should not bring it back. */
    @Query("""
        SELECT * FROM transactions
        WHERE amount = :amount AND type = :type AND origin IN ('SMS', 'NOTIFICATION') AND timestamp >= :since
        ORDER BY timestamp DESC
    """)
    suspend fun getCapturedSince(amount: Double, type: TxnType, since: Long): List<Transaction>

    /** Bin contents, most-recently-deleted first. */
    @Query("SELECT * FROM transactions WHERE deletedAt IS NOT NULL ORDER BY deletedAt DESC")
    fun getDeleted(): Flow<List<Transaction>>

    @Query("""
        SELECT merchant, SUM(amount) as total, COUNT(*) as count
        FROM transactions
        WHERE type = 'DEBIT' AND deletedAt IS NULL AND timestamp >= :sinceEpochMillis
        GROUP BY merchant
        ORDER BY total DESC
    """)
    fun getAppWiseSpend(sinceEpochMillis: Long): Flow<List<MerchantSpend>>

    @Query("""
        SELECT category, SUM(amount) as total
        FROM transactions
        WHERE type = 'DEBIT' AND deletedAt IS NULL AND timestamp >= :sinceEpochMillis
        GROUP BY category
        ORDER BY total DESC
    """)
    fun getCategorySpend(sinceEpochMillis: Long): Flow<List<CategorySpend>>

    @Query("""
        SELECT COALESCE(SUM(amount), 0) FROM transactions
        WHERE type = 'DEBIT' AND deletedAt IS NULL AND category = :category AND timestamp >= :sinceEpochMillis
    """)
    suspend fun getSpendForCategory(category: String, sinceEpochMillis: Long): Double

    @Query("""
        SELECT COALESCE(SUM(amount), 0) FROM transactions
        WHERE type = 'DEBIT' AND deletedAt IS NULL AND timestamp >= :sinceEpochMillis
    """)
    suspend fun getTotalSpend(sinceEpochMillis: Long): Double

    @Query("SELECT * FROM transactions WHERE type = 'DEBIT' AND deletedAt IS NULL AND timestamp >= :sinceEpochMillis ORDER BY timestamp ASC")
    suspend fun getDebitsSince(sinceEpochMillis: Long): List<Transaction>

    /**
     * Feature 13 (Heatmap, opt-in): local-day bucketed totals for a calendar-style view.
     * strftime('%Y-%m-%d', ...) with 'localtime' groups by the device's local calendar day,
     * not UTC, so it matches what the person actually sees on their phone.
     */
    @Query("""
        SELECT strftime('%Y-%m-%d', timestamp / 1000, 'unixepoch', 'localtime') as day, SUM(amount) as total
        FROM transactions
        WHERE type = 'DEBIT' AND deletedAt IS NULL AND timestamp >= :sinceEpochMillis
        GROUP BY day
    """)
    suspend fun getDailySpendSince(sinceEpochMillis: Long): List<DaySpend>

    @Query("""
        SELECT category, SUM(amount) as total
        FROM transactions
        WHERE type = 'DEBIT' AND deletedAt IS NULL AND timestamp >= :since AND timestamp < :until
        GROUP BY category
        ORDER BY total DESC
    """)
    suspend fun getCategorySpendBetween(since: Long, until: Long): List<CategorySpend>

    @Query("""
        SELECT COALESCE(SUM(splitAmountOwedToMe), 0) FROM transactions
        WHERE isShared = 1 AND deletedAt IS NULL AND splitAmountOwedToMe IS NOT NULL
    """)
    suspend fun getTotalOwedToMe(): Double
}
