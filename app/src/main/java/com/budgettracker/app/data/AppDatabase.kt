package com.budgettracker.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters

class Converters {
    @TypeConverter
    fun fromTxnType(type: TxnType): String = type.name

    @TypeConverter
    fun toTxnType(value: String): TxnType = TxnType.valueOf(value)
}

@Database(
    entities = [Transaction::class, Budget::class, CashbackEntry::class, SavingsGoal::class, ScamAlert::class, RecurringPayment::class],
    version = 6, // v6: added Transaction.deletedAt for the Bin (soft delete)
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun transactionDao(): TransactionDao
    abstract fun budgetDao(): BudgetDao
    abstract fun cashbackDao(): CashbackDao
    abstract fun savingsGoalDao(): SavingsGoalDao
    abstract fun scamAlertDao(): ScamAlertDao
    abstract fun recurringPaymentDao(): RecurringPaymentDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "budget_tracker.db"
                )
                    // Fine for a pre-release personal app: a schema bump just wipes local data
                    // instead of requiring a manual Migration. If you've already got data you
                    // care about, export a CSV/encrypted backup first (see the Data section
                    // in Settings) before updating to a new schema version.
                    .fallbackToDestructiveMigration()
                    .build().also { INSTANCE = it }
            }
        }
    }
}
