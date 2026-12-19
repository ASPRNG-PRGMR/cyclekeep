package dev.noobiegg.cyclekeep

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.LocalDate

/** Only the isolated offline debug application may run these synthetic store tests. */
class ForecastDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val app get() = compose.activity.application
    private val model get() = ViewModelProvider(compose.activity)[TrackerViewModel::class.java]

    private fun ready() {
        val tracker = model
        compose.waitUntil(20000) { !tracker.busy && (tracker.forecast != null || tracker.loadError) }
        compose.waitForIdle()
    }

    private fun enterLab() {
        assumeTrue(app.packageName.endsWith(".forecastlab"))
        assertEquals(PackageManager.PERMISSION_DENIED, app.checkSelfPermission(Manifest.permission.INTERNET))
        ready()
        assertFalse(model.developerMode)
        assertFalse(model.learnPattern)
        compose.runOnUiThread { model.chooseDeveloperMode(true) }
        ready()
    }

    @Test fun sandboxForecastLifecycle() {
        enterLab()
        val tracker = model
        compose.runOnUiThread { tracker.chooseLearning(false) }
        compose.onNodeWithText("Settings", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Replace test history with 20 alternating cycles").performScrollTo().performClick()
        ready()
        val median = requireNotNull(tracker.forecast)
        assertEquals(20, median.completed)
        assertEquals(0L, median.adjustment)
        compose.onNodeWithContentDescription("Learn from test cycles").performScrollTo().performClick()
        compose.waitUntil(10000) { tracker.forecast?.adjustment?.let { it < 0 } == true }
        val learned = tracker.forecast
        compose.onNodeWithText("Cycles", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Your recent pattern moved", substring = true).performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Replaying your current logs", substring = true).performScrollTo().assertIsDisplayed()

        val now = LocalDate.now()
        compose.runOnUiThread { tracker.refreshToday(now.plusDays(40)) }
        ready()
        compose.onNodeWithText("The estimated date has passed", substring = true).performScrollTo().assertIsDisplayed()
        assertEquals(learned, tracker.forecast)
        val future = DayEntry(now.plusDays(1), Flow.UNKNOWN, true)
        compose.runOnUiThread { tracker.save(future) }
        ready()
        assertEquals(learned, tracker.forecast)
        compose.runOnUiThread { tracker.refreshToday(future.date) }
        ready()
        assertEquals(21, tracker.forecast?.completed)
        compose.runOnUiThread { tracker.delete(future) }
        ready()
        assertEquals(learned, tracker.forecast)

        val old = tracker.entries[17]
        compose.runOnUiThread { tracker.delete(old) }
        ready()
        assertEquals(PeriodForecaster.forecast(CyclePattern.starts(tracker.entries), now, true), tracker.forecast)
        compose.runOnUiThread { tracker.save(old) }
        ready()
        assertEquals(learned, tracker.forecast)

        val backup = File(app.cacheDir, "forecast-test.cyclekeep")
        backup.writeBytes(BackupCrypto.encrypt(Records.encode(CyclePattern.samples()), charArrayOf()))
        compose.runOnUiThread { tracker.readBackup(Uri.fromFile(backup), charArrayOf()) }
        ready()
        assertNotNull(tracker.preview)
        compose.runOnUiThread { tracker.restore() }
        ready()
        assertEquals(6, tracker.forecast?.completed)
        compose.runOnUiThread { tracker.undoRestore() }
        ready()
        assertEquals(learned, tracker.forecast)
        backup.delete()

        // Force the atomic write to fail while the existing encrypted file stays readable.
        val blocked = File(app.noBackupFilesDir, "developer-history.enc.new")
        assertTrue(blocked.mkdir())
        // AtomicFile.openRead removes an empty .new directory.
        val marker = File(blocked, "busy")
        assertTrue(marker.createNewFile())
        try {
            compose.runOnUiThread { tracker.delete(old) }
            ready()
            assertTrue(old in tracker.entries)
            assertEquals(learned, tracker.forecast)
        } finally {
            marker.delete()
            blocked.delete()
        }

        val store = LocalStore(app, "developer-history", true)
        store.prepareUpdateCheckpoint(1)
        store.save(emptyList())
        compose.runOnUiThread { tracker.reload() }
        ready()
        assertTrue(tracker.loadError)
        assertNull(tracker.forecast)
        compose.runOnUiThread { tracker.recoverAfterUpdate() }
        ready()
        assertEquals(learned, tracker.forecast)
        compose.runOnUiThread {
            tracker.dismissUpdate()
            tracker.chooseLearning(false)
            assertEquals(median, tracker.forecast)
            repeat(10) {
                tracker.chooseLearning(true)
                tracker.chooseLearning(false)
            }
            tracker.chooseLearning(true)
            tracker.chooseDeveloperMode(false)
            assertNull(tracker.forecast)
        }
        ready()
        assertFalse(tracker.learnPattern)
        assertEquals(PeriodForecast(0), tracker.forecast)
    }

    @Test fun rebuildAfterProcessRestart() {
        // Run in a second instrumentation process after sandboxForecastLifecycle.
        assumeTrue(InstrumentationRegistry.getArguments().getString("verifyRestart") == "true")
        enterLab()
        assertTrue(model.learnPattern)
        assertEquals(20, model.forecast?.completed)
        assertTrue(requireNotNull(model.forecast).adjustment < 0)
        assertEquals(PeriodForecaster.forecast(CyclePattern.starts(model.entries), LocalDate.now(), true), model.forecast)
    }
}
