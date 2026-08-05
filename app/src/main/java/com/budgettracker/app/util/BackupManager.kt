package com.budgettracker.app.util

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import com.budgettracker.app.data.Budget
import com.budgettracker.app.data.CashbackEntry
import com.budgettracker.app.data.Transaction
import com.budgettracker.app.data.TxnType
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class BackupData(
    val transactions: List<Transaction>,
    val budgets: List<Budget>,
    val cashback: List<CashbackEntry>
)

/**
 * Backup format: [16-byte salt][12-byte IV][AES-GCM ciphertext of the JSON payload].
 * Nothing is written to disk unencrypted. The passphrase never leaves the device and isn't
 * stored anywhere -- if you forget it, the backup file can't be decrypted, by design.
 */
object BackupManager {

    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256

    fun export(context: Context, passphrase: String, data: BackupData): Uri {
        val json = toJson(data).toString().toByteArray(Charsets.UTF_8)

        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val iv = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val key = deriveKey(passphrase, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val ciphertext = cipher.doFinal(json)

        val dir = File(context.getExternalFilesDir(null), "backups").apply { mkdirs() }
        val file = File(dir, "budget_tracker_backup_${System.currentTimeMillis()}.bak")
        file.outputStream().use { out ->
            out.write(salt)
            out.write(iv)
            out.write(ciphertext)
        }

        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /** Throws if the passphrase is wrong or the file is corrupt/not a valid backup. */
    fun import(context: Context, uri: Uri, passphrase: String): BackupData {
        val bytes = context.contentResolver.openInputStream(uri)!!.use { it.readBytes() }
        require(bytes.size > 28) { "File is too small to be a valid backup." }

        val salt = bytes.copyOfRange(0, 16)
        val iv = bytes.copyOfRange(16, 28)
        val ciphertext = bytes.copyOfRange(28, bytes.size)

        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        val json = String(cipher.doFinal(ciphertext), Charsets.UTF_8)

        return fromJson(json)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }

    private fun toJson(data: BackupData): JSONObject {
        val root = JSONObject()

        val txnArray = JSONArray()
        for (t in data.transactions) {
            val o = JSONObject()
            o.put("amount", t.amount)
            o.put("type", t.type.name)
            o.put("merchant", t.merchant)
            o.put("category", t.category)
            o.put("sourceApp", t.sourceApp)
            o.put("rawText", t.rawText)
            o.put("timestamp", t.timestamp)
            o.put("origin", t.origin)
            o.put("note", t.note ?: JSONObject.NULL)
            o.put("isShared", t.isShared)
            o.put("sharedWith", t.sharedWith ?: JSONObject.NULL)
            o.put("splitAmountOwedToMe", t.splitAmountOwedToMe ?: JSONObject.NULL)
            txnArray.put(o)
        }
        root.put("transactions", txnArray)

        val budgetArray = JSONArray()
        for (b in data.budgets) {
            val o = JSONObject()
            o.put("category", b.category)
            o.put("monthlyLimit", b.monthlyLimit)
            o.put("alertThresholdPercent", b.alertThresholdPercent)
            budgetArray.put(o)
        }
        root.put("budgets", budgetArray)

        val cashbackArray = JSONArray()
        for (c in data.cashback) {
            val o = JSONObject()
            o.put("amount", c.amount)
            o.put("sourceApp", c.sourceApp)
            o.put("rawText", c.rawText)
            o.put("timestamp", c.timestamp)
            cashbackArray.put(o)
        }
        root.put("cashback", cashbackArray)

        return root
    }

    private fun fromJson(json: String): BackupData {
        val root = JSONObject(json)

        val transactions = mutableListOf<Transaction>()
        val txnArray = root.optJSONArray("transactions") ?: JSONArray()
        for (i in 0 until txnArray.length()) {
            val o = txnArray.getJSONObject(i)
            transactions.add(
                Transaction(
                    amount = o.getDouble("amount"),
                    type = TxnType.valueOf(o.getString("type")),
                    merchant = o.getString("merchant"),
                    category = o.getString("category"),
                    sourceApp = o.getString("sourceApp"),
                    rawText = o.getString("rawText"),
                    timestamp = o.getLong("timestamp"),
                    origin = o.getString("origin"),
                    note = o.optString("note").takeIf { o.has("note") && !o.isNull("note") },
                    isShared = o.optBoolean("isShared", false),
                    sharedWith = o.optString("sharedWith").takeIf { o.has("sharedWith") && !o.isNull("sharedWith") },
                    splitAmountOwedToMe = if (o.has("splitAmountOwedToMe") && !o.isNull("splitAmountOwedToMe")) o.getDouble("splitAmountOwedToMe") else null
                )
            )
        }

        val budgets = mutableListOf<Budget>()
        val budgetArray = root.optJSONArray("budgets") ?: JSONArray()
        for (i in 0 until budgetArray.length()) {
            val o = budgetArray.getJSONObject(i)
            budgets.add(
                Budget(
                    category = o.getString("category"),
                    monthlyLimit = o.getDouble("monthlyLimit"),
                    alertThresholdPercent = o.getInt("alertThresholdPercent")
                )
            )
        }

        val cashback = mutableListOf<CashbackEntry>()
        val cashbackArray = root.optJSONArray("cashback") ?: JSONArray()
        for (i in 0 until cashbackArray.length()) {
            val o = cashbackArray.getJSONObject(i)
            cashback.add(
                CashbackEntry(
                    amount = o.getDouble("amount"),
                    sourceApp = o.getString("sourceApp"),
                    rawText = o.getString("rawText"),
                    timestamp = o.getLong("timestamp")
                )
            )
        }

        return BackupData(transactions, budgets, cashback)
    }
}
