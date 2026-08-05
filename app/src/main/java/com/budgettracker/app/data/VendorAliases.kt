package com.budgettracker.app.data

import android.content.Context
import androidx.compose.runtime.mutableStateMapOf
import org.json.JSONObject

/**
 * Maps a detected identifier (phone number, VPA, or whatever raw string the parser extracted
 * as "merchant") to a custom display name the person has chosen, e.g. "9876543210" -> "Ann".
 *
 * The raw identifier is NEVER overwritten on the Transaction row itself -- it's always resolved
 * dynamically at display time via this store. That's what makes renaming automatically apply to
 * every past AND future transaction from the same sender, while still preserving the original
 * detected name (it's simply whatever's stored as the Transaction's `merchant` field, untouched).
 */
object VendorAliases {
    private const val PREFS = "vendor_aliases"

    val aliases = mutableStateMapOf<String, String>() // identifier -> display name

    private lateinit var prefs: android.content.SharedPreferences
    private var initialized = false

    fun init(context: Context) {
        if (initialized) return
        prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString("map", null)
        if (raw != null) {
            val obj = JSONObject(raw)
            obj.keys().forEach { key -> aliases[key] = obj.getString(key) }
        }
        initialized = true
    }

    /** Returns the custom display name for this identifier, or the identifier itself if none set. */
    fun resolve(identifier: String): String = aliases[identifier] ?: identifier

    fun hasAlias(identifier: String): Boolean = aliases.containsKey(identifier)

    fun setAlias(identifier: String, displayName: String) {
        aliases[identifier] = displayName
        persist()
    }

    fun removeAlias(identifier: String) {
        aliases.remove(identifier)
        persist()
    }

    private fun persist() {
        val obj = JSONObject()
        aliases.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit().putString("map", obj.toString()).apply()
    }
}
