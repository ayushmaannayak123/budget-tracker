package com.budgettracker.app.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.budgettracker.app.data.FeatureFlags
import com.budgettracker.app.data.Repository
import com.budgettracker.app.util.NotificationHelper
import java.util.concurrent.TimeUnit

/**
 * Feature 14 (Daily summary notification, opt-in). Scheduled unconditionally so toggling the
 * feature on/off in Settings doesn't need to touch WorkManager scheduling -- this just checks
 * the flag each run and skips quietly if it's off.
 */
class DailySummaryWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        if (!FeatureFlags.dailySummaryNotification.value) return Result.success()

        val repo = Repository(applicationContext)
        val (spentToday, count) = repo.todaySpendSummary()
        NotificationHelper.showDailySummary(applicationContext, spentToday, count)
        return Result.success()
    }

    companion object {
        private const val WORK_NAME = "daily_summary_notification"

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<DailySummaryWorker>(24, TimeUnit.HOURS).build()
            WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                WORK_NAME,
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        }
    }
}
