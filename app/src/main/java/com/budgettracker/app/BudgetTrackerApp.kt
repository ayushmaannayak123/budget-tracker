package com.budgettracker.app

import android.app.Application
import com.budgettracker.app.data.CategoryRules
import com.budgettracker.app.data.FeatureFlags
import com.budgettracker.app.data.VendorAliases
import com.budgettracker.app.worker.BudgetCheckWorker
import com.budgettracker.app.worker.DailySummaryWorker

class BudgetTrackerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        FeatureFlags.init(this)
        CategoryRules.init(this)
        VendorAliases.init(this)
        BudgetCheckWorker.schedule(this)
        DailySummaryWorker.schedule(this)
    }
}
