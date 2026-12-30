package com.budgettracker.app.util

import com.budgettracker.app.data.Budget
import com.budgettracker.app.data.CashbackEntry
import com.budgettracker.app.data.CategoryRule
import com.budgettracker.app.data.RecurringPayment
import com.budgettracker.app.data.SavingsGoal
import com.budgettracker.app.data.ScamAlert
import com.budgettracker.app.data.Transaction
import com.budgettracker.app.data.TxnType
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = android.app.Application::class)
class BackupCodecTest {

    @Test fun `everything survives a round trip`() {
        val data = BackupData(
            transactions = listOf(
                Transaction(0, 99.5, TxnType.DEBIT, "Swiggy", "Food Delivery", "Google Pay", "raw \"text\"", 1L, "SMS",
                    "lunch", true, "Rahul", 40.0, null),
                Transaction(0, 10.0, TxnType.CREDIT, "Priya", "Other", "PhonePe", "raw", 2L, "NOTIFICATION", deletedAt = 5L)
            ),
            budgets = listOf(Budget("Overall", 5000.0, 75)),
            cashback = listOf(CashbackEntry(0, 5.0, "Paytm", "raw", 3L)),
            savingsGoals = listOf(SavingsGoal(0, "Laptop", 60000.0, 1200.0, 9L), SavingsGoal(0, "Trip", 100.0)),
            recurringPayments = listOf(RecurringPayment(0, "Rent", 9000.0, "Other", "Cash", 5, false, "2026-12")),
            scamAlerts = listOf(ScamAlert(0, "msg", 0.5f, "HIGH", "a|b", "SMS", 4L, "SMS", true, "confirmed_scam")),
            categoryRules = listOf(CategoryRule("starbucks", "Food Delivery")),
            vendorAliases = mapOf("9876543210" to "Ann"),
            settings = mapOf("savingsGoals" to true)
        )
        assertEquals(data, BackupCodec.fromJson(BackupCodec.toJson(data).toString()))
    }

    @Test fun `backups from older versions still open`() {
        val old = """{"transactions":[],"budgets":[{"category":"Overall","monthlyLimit":100,"alertThresholdPercent":80}],"cashback":[]}"""
        val data = BackupCodec.fromJson(old)
        assertEquals(1, data.budgets.size)
        assertEquals(0, data.savingsGoals.size)
    }
}
