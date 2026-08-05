package com.budgettracker.app.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface RecurringPaymentDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(payment: RecurringPayment): Long

    @Update
    suspend fun update(payment: RecurringPayment)

    @Query("DELETE FROM recurring_payments WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM recurring_payments ORDER BY dayOfMonth ASC")
    fun getAll(): Flow<List<RecurringPayment>>

    @Query("SELECT * FROM recurring_payments WHERE active = 1")
    suspend fun getActiveOnce(): List<RecurringPayment>
}
