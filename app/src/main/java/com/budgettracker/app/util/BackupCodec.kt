package com.budgettracker.app.util

import com.budgettracker.app.data.Budget
import com.budgettracker.app.data.CashbackEntry
import com.budgettracker.app.data.CategoryRule
import com.budgettracker.app.data.RecurringPayment
import com.budgettracker.app.data.SavingsGoal
import com.budgettracker.app.data.ScamAlert
import com.budgettracker.app.data.Transaction
import com.budgettracker.app.data.TxnType
import org.json.JSONArray
import org.json.JSONObject

data class BackupData(
    val transactions: List<Transaction> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    val cashback: List<CashbackEntry> = emptyList(),
    val savingsGoals: List<SavingsGoal> = emptyList(),
    val recurringPayments: List<RecurringPayment> = emptyList(),
    val scamAlerts: List<ScamAlert> = emptyList(),
    val categoryRules: List<CategoryRule> = emptyList(),
    val vendorAliases: Map<String, String> = emptyMap(),
    val settings: Map<String, Any> = emptyMap()
)

/**
 * Turns a backup into JSON and back. Sections missing from the JSON come back empty, so backups
 * made by older versions of the app (transactions, budgets and cashback only) still restore.
 */
object BackupCodec {

    fun toJson(data: BackupData): JSONObject = JSONObject()
        .put("transactions", data.transactions.toJsonArray { t ->
            JSONObject()
                .put("amount", t.amount)
                .put("type", t.type.name)
                .put("merchant", t.merchant)
                .put("category", t.category)
                .put("sourceApp", t.sourceApp)
                .put("rawText", t.rawText)
                .put("timestamp", t.timestamp)
                .put("origin", t.origin)
                .put("note", t.note)
                .put("isShared", t.isShared)
                .put("sharedWith", t.sharedWith)
                .put("splitAmountOwedToMe", t.splitAmountOwedToMe)
                .put("deletedAt", t.deletedAt)
        })
        .put("budgets", data.budgets.toJsonArray { b ->
            JSONObject()
                .put("category", b.category)
                .put("monthlyLimit", b.monthlyLimit)
                .put("alertThresholdPercent", b.alertThresholdPercent)
        })
        .put("cashback", data.cashback.toJsonArray { c ->
            JSONObject()
                .put("amount", c.amount)
                .put("sourceApp", c.sourceApp)
                .put("rawText", c.rawText)
                .put("timestamp", c.timestamp)
        })
        .put("savingsGoals", data.savingsGoals.toJsonArray { g ->
            JSONObject()
                .put("name", g.name)
                .put("targetAmount", g.targetAmount)
                .put("savedAmount", g.savedAmount)
                .put("targetDateMillis", g.targetDateMillis)
        })
        .put("recurringPayments", data.recurringPayments.toJsonArray { p ->
            JSONObject()
                .put("name", p.name)
                .put("amount", p.amount)
                .put("category", p.category)
                .put("paymentMethod", p.paymentMethod)
                .put("dayOfMonth", p.dayOfMonth)
                .put("active", p.active)
                .put("lastLoggedYearMonth", p.lastLoggedYearMonth)
        })
        .put("scamAlerts", data.scamAlerts.toJsonArray { a ->
            JSONObject()
                .put("messageText", a.messageText)
                .put("riskScore", a.riskScore.toDouble())
                .put("riskLevel", a.riskLevel)
                .put("matchedSignals", a.matchedSignals)
                .put("sourceApp", a.sourceApp)
                .put("timestamp", a.timestamp)
                .put("origin", a.origin)
                .put("reviewed", a.reviewed)
                .put("userFeedback", a.userFeedback)
        })
        .put("categoryRules", data.categoryRules.toJsonArray { r ->
            JSONObject().put("keyword", r.keyword).put("category", r.category)
        })
        .put("vendorAliases", data.vendorAliases.toJsonObject())
        .put("settings", data.settings.toJsonObject())

    fun fromJson(json: String): BackupData {
        val root = JSONObject(json)
        return BackupData(
            transactions = root.list("transactions") { o ->
                Transaction(
                    amount = o.getDouble("amount"),
                    type = TxnType.valueOf(o.getString("type")),
                    merchant = o.getString("merchant"),
                    category = o.getString("category"),
                    sourceApp = o.getString("sourceApp"),
                    rawText = o.getString("rawText"),
                    timestamp = o.getLong("timestamp"),
                    origin = o.getString("origin"),
                    note = o.stringOrNull("note"),
                    isShared = o.optBoolean("isShared", false),
                    sharedWith = o.stringOrNull("sharedWith"),
                    splitAmountOwedToMe = if (o.isNull("splitAmountOwedToMe")) null else o.getDouble("splitAmountOwedToMe"),
                    deletedAt = o.longOrNull("deletedAt")
                )
            },
            budgets = root.list("budgets") { o ->
                Budget(o.getString("category"), o.getDouble("monthlyLimit"), o.getInt("alertThresholdPercent"))
            },
            cashback = root.list("cashback") { o ->
                CashbackEntry(0, o.getDouble("amount"), o.getString("sourceApp"), o.getString("rawText"), o.getLong("timestamp"))
            },
            savingsGoals = root.list("savingsGoals") { o ->
                SavingsGoal(0, o.getString("name"), o.getDouble("targetAmount"), o.getDouble("savedAmount"), o.longOrNull("targetDateMillis"))
            },
            recurringPayments = root.list("recurringPayments") { o ->
                RecurringPayment(
                    name = o.getString("name"),
                    amount = o.getDouble("amount"),
                    category = o.getString("category"),
                    paymentMethod = o.getString("paymentMethod"),
                    dayOfMonth = o.getInt("dayOfMonth"),
                    active = o.getBoolean("active"),
                    lastLoggedYearMonth = o.stringOrNull("lastLoggedYearMonth")
                )
            },
            scamAlerts = root.list("scamAlerts") { o ->
                ScamAlert(
                    messageText = o.getString("messageText"),
                    riskScore = o.getDouble("riskScore").toFloat(),
                    riskLevel = o.getString("riskLevel"),
                    matchedSignals = o.getString("matchedSignals"),
                    sourceApp = o.getString("sourceApp"),
                    timestamp = o.getLong("timestamp"),
                    origin = o.getString("origin"),
                    reviewed = o.getBoolean("reviewed"),
                    userFeedback = o.stringOrNull("userFeedback")
                )
            },
            categoryRules = root.list("categoryRules") { CategoryRule(it.getString("keyword"), it.getString("category")) },
            vendorAliases = root.map("vendorAliases") { it.toString() },
            settings = root.map("settings") { it }
        )
    }

    private fun <T> List<T>.toJsonArray(toObject: (T) -> JSONObject) =
        JSONArray().also { array -> forEach { array.put(toObject(it)) } }

    private fun Map<String, Any>.toJsonObject() =
        JSONObject().also { obj -> forEach { (key, value) -> obj.put(key, value) } }

    private fun <T> JSONObject.list(name: String, fromObject: (JSONObject) -> T): List<T> {
        val array = optJSONArray(name) ?: return emptyList()
        return (0 until array.length()).map { fromObject(array.getJSONObject(it)) }
    }

    private fun <V> JSONObject.map(name: String, convert: (Any) -> V): Map<String, V> {
        val obj = optJSONObject(name) ?: return emptyMap()
        return obj.keys().asSequence().associateWith { convert(obj.get(it)) }
    }

    private fun JSONObject.stringOrNull(name: String): String? = if (isNull(name)) null else getString(name)
    private fun JSONObject.longOrNull(name: String): Long? = if (isNull(name)) null else getLong(name)
}
