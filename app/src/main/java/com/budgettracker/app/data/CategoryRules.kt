package com.budgettracker.app.data

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import org.json.JSONArray
import org.json.JSONObject

data class CategoryRule(val keyword: String, val category: String)

/**
 * Feature 11 (Editable categorization, opt-in): lets the person teach the app new
 * merchant -> category mappings from inside the app, instead of editing Kotlin code.
 * These rules are checked before the built-in MerchantCategorizer rules, so they can
 * also be used to override a built-in guess.
 */
object CategoryRules {
    private const val PREFS = "category_rules"
    private const val KEY = "rules"

    val rules = mutableStateListOf<CategoryRule>()

    private lateinit var prefs: android.content.SharedPreferences
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY, null)
        if (raw != null) {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                rules.add(CategoryRule(o.getString("keyword"), o.getString("category")))
            }
        }
        initialized = true
    }

    /** Returns the category for this merchant if a custom rule matches, else null. */
    fun findCategory(merchant: String): String? {
        val lower = merchant.lowercase()
        return rules.firstOrNull { lower.contains(it.keyword.lowercase()) }?.category
    }

    fun addRule(keyword: String, category: String) {
        rules.removeAll { it.keyword.equals(keyword, ignoreCase = true) }
        rules.add(CategoryRule(keyword, category))
        persist()
    }

    fun removeRule(keyword: String) {
        rules.removeAll { it.keyword.equals(keyword, ignoreCase = true) }
        persist()
    }

    private fun persist() {
        val arr = JSONArray()
        rules.forEach {
            val o = JSONObject()
            o.put("keyword", it.keyword)
            o.put("category", it.category)
            arr.put(o)
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }
}
