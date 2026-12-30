package com.budgettracker.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ScamAlertDao {

    @Query("SELECT COUNT(*) FROM scam_alerts WHERE messageText = :text AND timestamp >= :since")
    suspend fun countSince(text: String, since: Long): Int

    @Insert
    suspend fun insert(alert: ScamAlert): Long

    @Update
    suspend fun update(alert: ScamAlert)

    @Query("DELETE FROM scam_alerts WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM scam_alerts ORDER BY timestamp DESC")
    fun getAll(): Flow<List<ScamAlert>>

    @Query("SELECT COUNT(*) FROM scam_alerts WHERE reviewed = 0")
    fun getUnreviewedCount(): Flow<Int>
}
