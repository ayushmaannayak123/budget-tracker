package com.budgettracker.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.WorkManager
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.ExistingPeriodicWorkPolicy
import com.budgettracker.app.data.FeatureFlags
import com.budgettracker.app.data.Repository
import com.budgettracker.app.util.NotificationHelper
import com.budgettracker.app.widget.BudgetWidgetProvider
import java.util.concurrent.TimeUnit

/**
 * Runs periodically as a safety net so budget alerts still fire even if the app process
 * was killed and missed a real-time notification/SMS event. Also logs any due recurring
 * payments so they aren't missed if the phone was off on the scheduled day.
 */
class BudgetCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val repo = Repository(applicationContext)

        if (FeatureFlags.recurringPayments.value) {
            repo.checkAndLogDuePayments()
        }

        val alerts = repo.checkBudgetAlerts()
        alerts.forEach { NotificationHelper.showBudgetAlert(applicationContext, it) }
        BudgetWidgetProvider.requestUpdate(applicationContext)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "budget_check_periodic"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<BudgetCheckWorker>(6, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
