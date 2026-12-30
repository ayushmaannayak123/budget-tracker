package com.budgettracker.app.data

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.budgettracker.app.util.BackupData
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class DatabaseTest {
    private val context: Context = ApplicationProvider.getApplicationContext()

    @Before fun loadSettings() {
        FeatureFlags.init(context)
        CategoryRules.init(context)
        VendorAliases.init(context)
    }

    private fun payment(text: String, origin: String, app: String, at: Long = 1_000_000_000L, merchant: String = "Swiggy") =
        Transaction(0, 250.0, TxnType.DEBIT, merchant, "Food Delivery", app, text, at, origin)

    @Test fun `updating from version 5 keeps the data`() = runBlocking {
        val name = "migration-test.db"
        // Build a version 6 file, then turn it back into version 5 by dropping the new column.
        Room.databaseBuilder(context, AppDatabase::class.java, name).build().apply {
            transactionDao().insert(payment("old row", "SMS", "HDFC Bank"))
            close()
        }
        SQLiteDatabase.openDatabase(context.getDatabasePath(name).path, null, SQLiteDatabase.OPEN_READWRITE).use { db ->
            db.execSQL("CREATE TABLE t5 AS SELECT * FROM transactions")
            val createSql = db.rawQuery("SELECT sql FROM sqlite_master WHERE name = 'transactions'", null)
                .use { it.moveToFirst(); it.getString(0) }
            db.execSQL("DROP TABLE transactions")
            db.execSQL(createSql.replace(Regex(",\\s*`deletedAt` INTEGER"), ""))
            val columns = db.rawQuery("PRAGMA table_info(transactions)", null)
                .use { c -> generateSequence { if (c.moveToNext()) c.getString(1) else null }.toList() }
            assertFalse("deletedAt" in columns)
            db.execSQL("INSERT INTO transactions SELECT ${columns.joinToString(",")} FROM t5")
            db.execSQL("DROP TABLE t5")
            db.version = 5
        }

        val upgraded = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .addMigrations(AppDatabase.MIGRATION_5_6).build()
        val rows = upgraded.transactionDao().getAll().first()
        upgraded.close()
        assertEquals(listOf("old row"), rows.map { it.rawText })
    }

    @Test fun `one payment seen twice is stored once, and a restore can be repeated`() = runBlocking {
        val repo = Repository(context)
        assertTrue(repo.addCapturedTransaction(payment("Rs 250 debited", "SMS", "HDFC Bank", merchant = "Unknown")))
        assertFalse(repo.addCapturedTransaction(payment("You paid ₹250 to Swiggy", "NOTIFICATION", "Google Pay")))
        assertEquals(listOf("Swiggy"), repo.allTransactionsSnapshot().map { it.merchant })

        val backup = BackupData(
            transactions = listOf(payment("from backup", "SMS", "SBI", at = 5L)),
            savingsGoals = listOf(SavingsGoal(0, "Laptop", 60000.0)),
            categoryRules = listOf(CategoryRule("chai", "Food Delivery")),
            vendorAliases = mapOf("9876543210" to "Ann"),
            settings = mapOf("savingsGoals" to true, "dailyLimitAmount" to 400)
        )
        repeat(2) { repo.restoreBackup(backup) }
        assertEquals(2, repo.allTransactionsSnapshot().size)
        assertEquals(1, repo.allSavingsGoals().first().size)
        assertEquals("Food Delivery", CategoryRules.findCategory("Chai Point"))
        assertEquals("Ann", VendorAliases.resolve("9876543210"))
        assertTrue(FeatureFlags.savingsGoals.value)
        assertEquals(400.0, FeatureFlags.dailyLimitAmount.value, 0.001)
    }
}
