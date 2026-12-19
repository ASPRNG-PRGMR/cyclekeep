package dev.noobiegg.cyclekeep

import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

/** Requires an unlocked, disposable Lab install with Appear on top allowed. */
class UnlockDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val app get() = compose.activity.application

    private fun ready(): TrackerViewModel {
        assumeTrue(app.packageName.endsWith(".forecastlab"))
        check(Settings.canDrawOverlays(app)) { "Allow Appear on top for the Lab install." }
        val model = ViewModelProvider(compose.activity)[TrackerViewModel::class.java]
        compose.waitUntil(10000) { !model.busy && model.forecast != null }
        compose.runOnUiThread {
            compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        return model
    }

    @Test fun secureWindowOnceAndStop() {
        val model = ready()
        assumeTrue(model.entries.isEmpty())
        val prefs = app.getSharedPreferences("daily-window", Context.MODE_PRIVATE)
        val previous = prefs.getLong("lastShown", Long.MIN_VALUE)
        val enabled = model.dailyWindow
        val manager = app.getSystemService(NotificationManager::class.java)
        fun status() = manager.activeNotifications.firstOrNull { it.id == UnlockService.STATUS_ID }?.notification
        try {
            prefs.edit().remove("lastShown").apply()
            compose.onNodeWithText("Settings", useUnmergedTree = true).performClick()
            compose.onNodeWithText("Preview daily window").assertDoesNotExist()
            compose.onNodeWithText("Test on next unlock").assertDoesNotExist()
            assertFalse(prefs.contains("lastShown"))
            if (!enabled) compose.onNodeWithContentDescription("First unlock of the day").performScrollTo().performClick()
            compose.waitUntil(10000) { status() != null }
            assertEquals(Notification.VISIBILITY_SECRET, status()!!.visibility)
            // Boot completion uses the same guarded path as ACTION_USER_PRESENT.
            assertTrue(UnlockService.resumeIfEnabled(app, boot = true))
            compose.waitUntil(5000) { prefs.contains("lastShown") }
            assertEquals(LocalDate.now().toEpochDay(), prefs.getLong("lastShown", -1))
            compose.onNodeWithText("Dismiss for today").assertIsDisplayed().performClick()
            compose.waitForIdle()
            assertTrue(UnlockService.resumeIfEnabled(app, boot = true))
            Thread.sleep(600)
            compose.onNodeWithText("Dismiss for today").assertDoesNotExist()
            compose.onNodeWithContentDescription("Developer mode").performScrollTo().performClick()
            compose.waitUntil(10000) { model.developerMode && !model.busy && model.forecast != null }
            compose.onNodeWithText("First unlock of the day").assertDoesNotExist()
            compose.onNodeWithText("Preview daily window").performScrollTo().performClick()
            compose.onNodeWithText("Dismiss test").assertIsDisplayed().performClick()
            compose.onNodeWithText("Test on next unlock").performScrollTo().performClick()
            compose.onNodeWithText("Cancel unlock test").performScrollTo().performClick()
            assertFalse(UnlockService.testPending)
            compose.onNodeWithText("Test on next unlock").performScrollTo().performClick()
            assertTrue(UnlockService.testPending)
            assertTrue(UnlockService.resumeIfEnabled(app, boot = true))
            compose.waitUntil(5000) { !UnlockService.testPending }
            compose.onNodeWithText("Dismiss test").assertIsDisplayed().performClick()
            assertEquals(LocalDate.now().toEpochDay(), prefs.getLong("lastShown", -1))
            assertTrue(UnlockService.resumeIfEnabled(app, boot = true))
            Thread.sleep(600)
            compose.onNodeWithText("Dismiss for today").assertDoesNotExist()
            compose.onNodeWithText("Test on next unlock").performScrollTo().performClick()
            status()!!.actions.single().actionIntent.send()
            compose.waitUntil(5000) { !UnlockService.enabled(app) && status() == null }
            assertFalse(UnlockService.testPending)
            compose.onNodeWithText("Test on next unlock").performScrollTo().performClick()
            compose.waitUntil(10000) { status() != null }
            assertFalse(UnlockService.enabled(app))
            assertTrue(UnlockService.resumeIfEnabled(app, boot = true))
            compose.waitUntil(5000) { !UnlockService.testPending }
            compose.onNodeWithText("Cyclekeep · Test").assertIsDisplayed()
            compose.onNodeWithText("Dismiss test").performClick()
            compose.waitUntil(5000) { status() == null }
            assertFalse(UnlockService.enabled(app))
            compose.onNodeWithText("Test on next unlock").performScrollTo().performClick()
            compose.waitUntil(10000) { status() != null }
            compose.onNodeWithText("Exit").performClick()
            compose.waitUntil(10000) { !model.developerMode && !model.busy && status() == null }
            assertFalse(UnlockService.testPending)
            compose.onNodeWithText("Test on next unlock").assertDoesNotExist()
        } finally {
            prefs.edit().putLong("lastShown", previous).apply()
            compose.runOnUiThread {
                if (model.developerMode) model.chooseDeveloperMode(false)
                model.chooseDailyWindow(enabled)
            }
        }
    }

    @Test fun enableForManualUnlock() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("enableDailyWindow") == "true")
        val model = ready()
        compose.runOnUiThread {
            model.chooseDailyWindow(true)
            model.chooseReminders(model.reminderPlan.copy(enabled = true))
        }
        assertTrue(model.dailyWindow)
    }
}
