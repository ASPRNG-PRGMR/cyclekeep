package dev.noobiegg.cyclekeep

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** App-private, encrypted, atomic storage. Missing keys/corruption fail closed. */
class LocalStore(context: Context, private val name: String = "history", private val allowFutureDates: Boolean = false) {
    private companion object { val storageLock = Any() }
    private val file = AtomicFile(File(context.noBackupFilesDir, "$name.enc"))
    private val previous = AtomicFile(File(context.noBackupFilesDir, "$name.before-restore.enc"))
    private val alias = "cyclekeep.$name.v1"
    private val aad = "cyclekeep-local-v1".toByteArray()

    private fun key(create: Boolean): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        check(create) { "The device encryption key is missing. Restore an exported backup; do not clear app storage." }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setKeySize(256).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }

    private fun read(source: AtomicFile): List<DayEntry> {
        if (!exists(source)) return emptyList()
        val bytes = source.openRead().use { it.readLimited(Records.MAX_BYTES + 30) }
        check(bytes.size in 29..(Records.MAX_BYTES + 28)) { "Local history is incomplete or too large." }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(false), GCMParameterSpec(128, bytes.copyOfRange(0, 12)))
        cipher.updateAAD(aad)
        val plain = cipher.doFinal(bytes.copyOfRange(12, bytes.size))
        return try { Records.decode(plain, allowFutureDates) } finally { plain.fill(0) }
    }

    private fun write(target: AtomicFile, entries: List<DayEntry>) {
        val plain = Records.encode(entries, allowFutureDates)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val bytes = try {
            cipher.init(Cipher.ENCRYPT_MODE, key(true))
            cipher.updateAAD(aad)
            cipher.iv + cipher.doFinal(plain)
        } finally { plain.fill(0) }
        val stream = target.startWrite()
        try { stream.write(bytes); target.finishWrite(stream) }
        catch (error: Exception) { target.failWrite(stream); throw error }
    }

    fun load(): List<DayEntry> = synchronized(storageLock) { read(file) }
    fun save(entries: List<DayEntry>) = synchronized(storageLock) { write(file, entries) }
    fun restore(entries: List<DayEntry>) = synchronized(storageLock) {
        // A readable old history is retained before replacement; failure aborts the restore.
        write(previous, load())
        write(file, entries)
    }
    fun undoRestore(): List<DayEntry> = synchronized(storageLock) {
        check(exists(previous)) { "No pre-restore copy is available." }
        val records = read(previous)
        write(file, records)
        previous.delete()
        records
    }
    private fun exists(target: AtomicFile): Boolean = target.baseFile.exists() || File(target.baseFile.path + ".bak").exists()
    fun hasPrevious(): Boolean = synchronized(storageLock) { exists(previous) }
}
