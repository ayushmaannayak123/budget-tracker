package com.budgettracker.app.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

class Converters {
    @TypeConverter
    fun fromTxnType(type: TxnType): String = type.name

    @TypeConverter
    fun toTxnType(value: String): TxnType = TxnType.valueOf(value)
}

@Database(
    entities = [Transaction::class, Budget::class, CashbackEntry::class, SavingsGoal::class, ScamAlert::class, RecurringPayment::class],
    version = 6, // v6: added Transaction.deletedAt for the Bin (soft delete)
    exportSchema = true // written to app/schemas, so future migrations can be checked against it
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
                    // Changing an entity? Bump the version and add a Migration here. If one is
                    // missing the app stops with an error instead of erasing the user's data.
                    .addMigrations(MIGRATION_5_6)
                    // The table layouts of these early builds were never recorded, so there is
                    // nothing to migrate from. Every version from 5 on keeps its data.
                    .fallbackToDestructiveMigrationFrom(1, 2, 3, 4)
                    .build().also { INSTANCE = it }
            }
        }

        /** Added the Bin. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN deletedAt INTEGER")
            }
        }
    }
}
