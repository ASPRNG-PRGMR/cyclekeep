package dev.noobiegg.cyclekeep

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test

/** No history reads or writes; uses only an in-memory synthetic payload. */
class BackupOptionsDeviceTest {
    @get:Rule val compose = createComposeRule()

    @Test fun exportAcceptsEmptyAndSingleCharacterButRequiresMatchingConfirmation() {
        var received: String? = null
        compose.setContent {
            CyclekeepTheme("Light") { PasswordDialog(true, {}) { received = String(it); it.fill('\u0000') } }
        }
        compose.onNodeWithText("Choose backup location").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals("", received) }
        compose.onNodeWithText("Backup passphrase (optional)").performTextInput("a")
        compose.onNodeWithText("Choose backup location").assertIsNotEnabled()
        compose.onNodeWithText("Repeat passphrase").performTextInput("a")
        compose.onNodeWithText("Choose backup location").assertIsEnabled().performClick()
        compose.runOnIdle { assertEquals("a", received) }
    }

    @Test fun restoreAcceptsEmptyPassphraseAndAndroidCryptoRoundTripsShortPasswords() {
        compose.setContent { CyclekeepTheme("Light") { PasswordDialog(false, {}) {} } }
        compose.onNodeWithText("Preview backup").assertIsEnabled()
        val plain = Records.encode(emptyList())
        listOf("", "a").forEach { password ->
            val backup = BackupCrypto.encrypt(plain, password.toCharArray())
            assertArrayEquals(plain, BackupCrypto.decrypt(backup, password.toCharArray()))
            assertThrows(IllegalArgumentException::class.java) { BackupCrypto.decrypt(backup, "wrong".toCharArray()) }
        }
    }
}
