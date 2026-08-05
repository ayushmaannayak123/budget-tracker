package com.budgettracker.app.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.RemoteViews
import com.budgettracker.app.R
import com.budgettracker.app.data.Repository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Home screen widget showing this month's total spend. Placing the widget on the home screen
 * is itself the opt-in -- there's no separate Settings toggle gating whether it updates,
 * since a widget that silently stops refreshing (with no visible explanation why) is much
 * more confusing than just having it work once it's added.
 */
class BudgetWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val repo = Repository(context)
        CoroutineScope(Dispatchers.IO).launch {
            val total = try {
                repo.categorySpend().first().sumOf { it.total }
            } catch (e: Exception) {
                Log.w("BudgetWidget", "Failed to load spend total", e)
                null
            }

            val views = RemoteViews(context.packageName, R.layout.widget_budget)
            views.setTextViewText(
                R.id.widget_amount,
                if (total != null) "₹%.2f".format(total) else "--"
            )
            for (id in appWidgetIds) {
                appWidgetManager.updateAppWidget(id, views)
            }
        }
    }

    companion object {
        fun requestUpdate(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, BudgetWidgetProvider::class.java))
            if (ids.isNotEmpty()) {
                val intent = Intent(context, BudgetWidgetProvider::class.java).apply {
                    action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                    putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                }
                context.sendBroadcast(intent)
            }
        }
    }
}
