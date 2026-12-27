package com.budgettracker.app.util

import android.content.Context
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Backup format: [16-byte salt][12-byte IV][AES-GCM ciphertext of the JSON payload].
 * Nothing is written to disk unencrypted. The passphrase never leaves the device and isn't
 * stored anywhere -- if you forget it, the backup file can't be decrypted, by design.
 */
object BackupManager {

    private const val PBKDF2_ITERATIONS = 100_000
    private const val KEY_LENGTH_BITS = 256

    fun export(context: Context, passphrase: String, data: BackupData): Uri {
        val json = BackupCodec.toJson(data).toString().toByteArray(Charsets.UTF_8)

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

        return BackupCodec.fromJson(json)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }
}
