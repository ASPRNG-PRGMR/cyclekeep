package dev.noobiegg.cyclekeep

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Versioned binary envelope using standard JCA primitives; see android/README.md. */
object BackupCrypto {
    private val magic = byteArrayOf(0x43, 0x4b, 0x42, 0x01) // CKB + version 1
    const val MAX_FILE_BYTES = Records.MAX_BYTES + 48
    private const val ITERATIONS = 600_000

    private fun key(password: CharArray, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(password, salt, ITERATIONS, 256)
        return try {
            val bytes = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
            try { SecretKeySpec(bytes, "AES") } finally { bytes.fill(0) }
        } finally { spec.clearPassword() }
    }

    fun encrypt(plain: ByteArray, password: CharArray): ByteArray {
        require(password.size >= 12) { "Use a backup passphrase of at least 12 characters." }
        require(plain.size <= Records.MAX_BYTES) { "History is too large to export." }
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(password, salt))
        check(cipher.iv.size == 12)
        cipher.updateAAD(magic)
        return magic + salt + cipher.iv + cipher.doFinal(plain)
    }

    fun decrypt(bytes: ByteArray, password: CharArray): ByteArray {
        require(bytes.size in 48..MAX_FILE_BYTES && bytes.take(4).toByteArray().contentEquals(magic)) {
            "Choose an encrypted Cyclekeep backup (.cyclekeep), version 1."
        }
        try {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(password, bytes.copyOfRange(4, 20)), GCMParameterSpec(128, bytes.copyOfRange(20, 32)))
            cipher.updateAAD(magic)
            return cipher.doFinal(bytes.copyOfRange(32, bytes.size))
        } catch (error: Exception) {
            throw IllegalArgumentException("The passphrase is incorrect or the backup is damaged. Nothing was changed.", error)
        }
    }
}
