package com.budgettracker.app.util

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.budgettracker.app.data.ScamAlert
import com.budgettracker.app.data.Transaction
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CsvExporter {

    /** Quotes a value. Names come from messages, so a leading = + - @ is escaped too, or a
     * spreadsheet would run it as a formula. */
    internal fun csvField(value: String): String {
        val isFormula = value.firstOrNull()?.let { it in "=+-@" } == true && value.toDoubleOrNull() == null
        val safe = if (isFormula) "'$value" else value
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }

    fun exportTransactions(context: Context, transactions: List<Transaction>): Uri {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val header = "Date,Merchant,Category,Type,Amount,PaidVia,Origin,Note\n"
        val sb = StringBuilder(header)
        for (t in transactions) {
            val date = dateFmt.format(Date(t.timestamp))
            sb.append(
                listOf(date, t.merchant, t.category, t.type.name, t.amount.toString(), t.sourceApp, t.origin, t.note.orEmpty())
                    .joinToString(",") { csvField(it) }
            ).append('\n')
        }

        val exportDir = File(context.getExternalFilesDir(null), "exports").apply { mkdirs() }
        val file = File(exportDir, "budget_tracker_${System.currentTimeMillis()}.csv")
        file.writeText(sb.toString())

        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /**
     * Exports reviewed scam alerts (ones you've marked "confirmed scam" or "not a scam") in a
     * format the offline training pipeline can ingest directly (see
     * scam_detector_training/ingest_feedback.py) -- text,label,source,timestamp. Only reviewed
     * alerts are included, since unreviewed ones don't have a trustworthy label yet.
     */
    fun exportScamFeedback(context: Context, alerts: List<ScamAlert>): Uri {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val header = "text,label,source,timestamp\n"
        val sb = StringBuilder(header)
        for (a in alerts) {
            val label = if (a.userFeedback == "confirmed_scam") "scam" else "legit"
            val text = a.messageText.replace("\"", "'").replace("\n", " ")
            val date = dateFmt.format(Date(a.timestamp))
            sb.append("\"$text\",$label,\"${a.sourceApp}\",\"$date\"\n")
        }

        val exportDir = File(context.getExternalFilesDir(null), "exports").apply { mkdirs() }
        val file = File(exportDir, "scam_feedback_${System.currentTimeMillis()}.csv")
        file.writeText(sb.toString())

        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }
}
