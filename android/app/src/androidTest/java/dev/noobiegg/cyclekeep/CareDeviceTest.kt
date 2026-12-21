package dev.noobiegg.cyclekeep

import android.graphics.Bitmap
import android.net.Uri
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.unit.Density
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

class CareDeviceTest : TrackerDeviceTest() {
    private fun ready(model: TrackerViewModel) { compose.waitUntil(15000) { !model.busy }; compose.waitUntil(10000) { model.message == null }; compose.waitForIdle() }
    private fun tap(text: String) { compose.onNodeWithText(text).performScrollTo().performClick(); compose.waitForIdle() }
    private fun capture(name: String) {
        compose.runOnUiThread { compose.activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
        compose.waitForIdle()
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val dir = File(compose.activity.getExternalFilesDir(null), "care-checks").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun careFormsPainBackupAndSandboxIsolation() {
        val model = ViewModelProvider(compose.activity)[TrackerViewModel::class.java]
        ready(model)
        val original = HistorySnapshot(model.entries, model.care)
        val theme = model.theme
        val backup = File(compose.activity.cacheDir, "test-care-backup.cyclekeep")
        try {
            compose.runOnUiThread { model.chooseDeveloperMode(true) }
            ready(model)
            compose.runOnUiThread { model.loadSamples(empty = true); model.chooseTheme("Light") }
            ready(model)
            tap("Log this day")
            tap("Pain, symptoms & note")
            compose.onNode(hasText("8") and isSelectable()).performScrollTo().performClick()
            tap("More than a day")
            tap("Save today")
            ready(model)
            assertEquals(8, model.entries.single().pain)
            assertEquals(PainDuration.ONGOING, model.entries.single().painDuration)
            compose.onNodeWithText("Care").performClick()
            tap("Add pill plan")
            compose.onNodeWithText("Pill name").performTextInput("Test prescription")
            tap("Pill time · 09:00")
            compose.onNodeWithContentDescription("10 o'clock").performClick()
            compose.onNodeWithContentDescription("10 o'clock").assertIsSelected()
            compose.onNodeWithContentDescription("30 minutes").assertDoesNotExist()
            compose.onNodeWithText("Minute").performClick()
            compose.onNodeWithContentDescription("30 minutes").performClick()
            compose.onNodeWithText("Set time").performClick()
            tap("Pill time · 10:30")
            tap("Use keypad")
            fun pressDigit(digit: String) {
                compose.onNode(hasText(digit) and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)).performClick()
            }
            pressDigit("2")
            pressDigit("4")
            compose.onNodeWithText("Set time").assertIsNotEnabled()
            compose.onNodeWithText("Hour", useUnmergedTree = true).performClick()
            pressDigit("0")
            pressDigit("9")
            compose.onNodeWithText("Set time").performClick()
            compose.onNodeWithText("Save plan").performClick()
            ready(model)
            assertEquals("Test prescription", model.care.plans.single().name)
            assertEquals(LocalTime.of(9, 30), model.care.plans.single().time)
            tap("Taken")
            ready(model)
            assertEquals(DoseStatus.TAKEN, model.care.doses.single().status)
            tap("Skipped")
            ready(model)
            assertEquals(DoseStatus.SKIPPED, model.care.doses.single().status)
            tap("Clear log")
            ready(model)
            assertTrue(model.care.doses.isEmpty())
            tap("Taken")
            ready(model)
            tap("Edit plan")
            compose.onNodeWithText("Prescribed instructions (optional)").performScrollTo().performTextInput("Synthetic instructions")
            compose.onNodeWithText("Save plan").performClick()
            ready(model)
            assertEquals(1, model.care.doses.size)
            compose.onNodeWithText("Care & plans").performScrollTo()
            capture("pills-light")
            tap("🩺 Visits")
            tap("Add appointment")
            tap("Visit time · 09:00")
            compose.onNodeWithContentDescription("11 o'clock").performClick()
            tap("Set time")
            compose.onNodeWithText("Visit time · 11:00").assertExists()
            compose.onNodeWithText("Doctor or clinic").performTextInput("Test clinic")
            compose.onNodeWithText("Questions, place or notes").performScrollTo().performTextInput("Discuss pain duration")
            compose.onNodeWithText("Save appointment").performClick()
            ready(model)
            assertEquals(LocalTime.of(11, 0), model.care.appointments.single().time)
            tap("Mark complete")
            ready(model)
            assertTrue(model.care.appointments.single().completed)
            compose.onNodeWithText("Care & plans").performScrollTo()
            capture("visits-light")
            tap("🌷 Guides")
            capture("guides-light")
            tap("💊 Pills")
            val snapshot = HistorySnapshot(model.entries, model.care)
            compose.runOnUiThread { model.reload() }
            ready(model)
            assertEquals(snapshot, HistorySnapshot(model.entries, model.care))
            backup.writeBytes(BackupCrypto.encrypt(Records.encode(snapshot.entries, true, snapshot.care), "x".toCharArray()))
            compose.runOnUiThread { model.loadSamples(empty = true) }
            ready(model)
            compose.runOnUiThread { model.readBackup(Uri.fromFile(backup), "x".toCharArray()) }
            ready(model)
            assertEquals(snapshot, model.preview)
            compose.onNodeWithText("Replace history").performClick()
            ready(model)
            assertEquals(snapshot, HistorySnapshot(model.entries, model.care))
            compose.runOnUiThread { model.undoRestore() }
            ready(model)
            assertEquals(HistorySnapshot(), HistorySnapshot(model.entries, model.care))
            // Future checklist logging is available in the sandbox too.
            compose.runOnUiThread { model.loadSamples() }
            ready(model)
            compose.runOnUiThread { model.logDose(model.care.plans.single(), LocalDate.now().plusDays(2), DoseStatus.TAKEN) }
            ready(model)
            assertTrue(model.care.doses.any { it.date > LocalDate.now() })
            compose.runOnUiThread {
                compose.activity.setContent {
                    val density = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(density.density, 1.5f)) {
                        CyclekeepTheme(model.theme) { TrackerApp(model) }
                    }
                }
            }
            compose.waitForIdle()
            compose.onNodeWithText("Care").performClick()
            capture("pills-large-text")
            tap("Taken")
            ready(model)
            tap("🩺 Visits")
            capture("visits-large-text")
            tap("🌷 Guides")
            capture("guides-large-text")
        } finally {
            backup.delete()
            ready(model)
            compose.runOnUiThread { model.chooseTheme(theme); model.chooseDeveloperMode(false) }
            ready(model)
            assertEquals(original, HistorySnapshot(model.entries, model.care))
            compose.runOnUiThread { if (!model.allowScreenshots) compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) }
        }
    }
}
