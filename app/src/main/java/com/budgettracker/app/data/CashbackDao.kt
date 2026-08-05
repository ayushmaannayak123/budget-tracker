package com.budgettracker.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

data class AppCashback(val sourceApp: String, val total: Double, val count: Int)

@Dao
interface CashbackDao {

    @Insert
    suspend fun insert(entry: CashbackEntry): Long

    @Query("""
        SELECT sourceApp, SUM(amount) as total, COUNT(*) as count
        FROM cashback_entries
        WHERE timestamp >= :sinceEpochMillis
        GROUP BY sourceApp
        ORDER BY total DESC
    """)
    fun getCashbackByApp(sinceEpochMillis: Long): Flow<List<AppCashback>>

    @Query("SELECT * FROM cashback_entries ORDER BY timestamp DESC")
    fun getAll(): Flow<List<CashbackEntry>>
}
