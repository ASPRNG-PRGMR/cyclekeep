package dev.noobiegg.cyclekeep

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.LocalDate
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class StorageDeviceTest {
    @Test fun keystoreStorageSurvivesReopenAndRejectsTampering() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "test-${UUID.randomUUID()}"
        val record = DayEntry(LocalDate.of(2024, 2, 29), Flow.MEDIUM, true, note = "SYNTHETIC-DEVICE-CHECK")
        val store = LocalStore(context, name)
        try {
            store.save(listOf(record))
            assertEquals(listOf(record), LocalStore(context, name).load())
            val file = File(context.noBackupFilesDir, "$name.enc")
            val bytes = file.readBytes()
            assertFalse(bytes.toString(Charsets.UTF_8).contains(record.note))
            store.restore(emptyList())
            assertTrue(store.load().isEmpty())
            assertTrue(store.hasPrevious())
            assertEquals(listOf(record), store.undoRestore())
            val changed = file.readBytes()
            changed[changed.lastIndex] = (changed.last().toInt() xor 1).toByte()
            file.writeBytes(changed)
            assertThrows(Exception::class.java) { store.load() }
        } finally {
            context.noBackupFilesDir.listFiles()?.filter { it.name.startsWith(name) }?.forEach { it.delete() }
            java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry("cyclekeep.$name.v1") }
        }
    }

    @Test fun fullSnapshotPreservesCareDuringDailyEditsAndRestoreUndo() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "test-care-${UUID.randomUUID()}"
        val store = LocalStore(context, name)
        val care = CareData.samples()
        val record = DayEntry(LocalDate.now(), Flow.NONE, pain = 6, painDuration = PainDuration.HOURS)
        try {
            store.saveSnapshot(HistorySnapshot(listOf(record), care))
            store.save(listOf(record.copy(note = "Edited day")))
            assertEquals(care, LocalStore(context, name).loadSnapshot().care)
            val before = store.loadSnapshot()
            store.restoreSnapshot(HistorySnapshot())
            assertEquals(HistorySnapshot(), store.loadSnapshot())
            assertEquals(before, store.undoRestoreSnapshot())
            val bytes = Records.encode(before.entries, care = before.care)
            store.restoreSnapshot(Records.decodeSnapshot(BackupCrypto.decrypt(BackupCrypto.encrypt(bytes, charArrayOf()), charArrayOf())))
            assertEquals(before, store.loadSnapshot())
        } finally {
            context.noBackupFilesDir.listFiles()?.filter { it.name.startsWith(name) }?.forEach { it.delete() }
            java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry("cyclekeep.$name.v1") }
        }
    }

    @Test fun portableBackupDoesNotDependOnTheOriginalDeviceKey() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "test-restore-${UUID.randomUUID()}"
        val record = DayEntry(LocalDate.of(2024, 3, 1), Flow.LIGHT, note = "SYNTHETIC-RESTORE-CHECK")
        val password = "test-only-portable-passphrase".toCharArray()
        try {
            val exported = BackupCrypto.encrypt(Records.encode(listOf(record)), password)
            val fresh = LocalStore(context, name)
            fresh.restore(Records.decode(BackupCrypto.decrypt(exported, password)))
            assertEquals(listOf(record), LocalStore(context, name).load())
            assertThrows(IllegalArgumentException::class.java) { BackupCrypto.decrypt(exported, "incorrect".toCharArray()) }
            assertEquals(listOf(record), fresh.load())
        } finally {
            password.fill('\u0000')
            context.noBackupFilesDir.listFiles()?.filter { it.name.startsWith(name) }?.forEach { it.delete() }
            java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry("cyclekeep.$name.v1") }
        }
    }

    @Test fun updateCheckpointSurvivesReopenAndKeepsTheCopyOnMismatch() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "test-update-${UUID.randomUUID()}"
        val store = LocalStore(context, name)
        val entry = DayEntry(LocalDate.now(), Flow.LIGHT, note = "SYNTHETIC-UPDATE-CHECK")
        val original = HistorySnapshot(listOf(entry), CareData.samples())
        try {
            store.saveSnapshot(original)
            store.prepareUpdateCheckpoint(42)
            val reopened = LocalStore(context, name)
            assertEquals(42L, reopened.pendingUpdateTarget())
            val changed = original.copy(entries = listOf(entry.copy(note = "Changed after checkpoint")))
            reopened.saveSnapshot(changed)
            assertThrows(IllegalStateException::class.java) { reopened.verifyUpdatedHistory() }
            assertEquals(changed, reopened.loadSnapshot())
            assertEquals(42L, reopened.pendingUpdateTarget())
            assertEquals(original, reopened.recoverUpdateHistory())
            assertNull(reopened.pendingUpdateTarget())
            assertEquals(changed, reopened.undoRestoreSnapshot())

            reopened.prepareUpdateCheckpoint(43)
            assertEquals(changed, LocalStore(context, name).verifyUpdatedHistory())
            assertNull(reopened.pendingUpdateTarget())
            assertFalse(File(context.noBackupFilesDir, "$name.before-update.enc").exists())
        } finally {
            context.noBackupFilesDir.listFiles()?.filter { it.name.startsWith(name) }?.forEach { it.delete() }
            java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null); deleteEntry("cyclekeep.$name.v1") }
        }
    }
}
