package dev.noobiegg.cyclekeep

import android.graphics.Bitmap
import android.view.WindowManager
import androidx.lifecycle.ViewModelProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File
import java.time.LocalDate

/** All mutations use the developer store; never edits personal history. */
class DeveloperModeDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun ready(model: TrackerViewModel) { compose.waitUntil(10000) { !model.busy }; compose.waitForIdle() }
    private fun screenshot(name: String) {
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        Thread.sleep(400)
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val dir = File(compose.activity.getExternalFilesDir(null), "ui-checks").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
    @Test fun sandboxAllowsAnyDayAndBrowsesEarlierCalendars() {
        val model = ViewModelProvider(compose.activity)[TrackerViewModel::class.java]
        ready(model)
        val original = model.entries.toList()
        val duration = model.periodDays
        try {
            compose.runOnUiThread { model.chooseDeveloperMode(true) }
            ready(model)
            compose.runOnUiThread { model.choosePeriodDays(5); model.loadSamples() }
            ready(model)
            assertEquals(7, model.entries.count { it.periodStart })
            compose.runOnUiThread { model.save(DayEntry(LocalDate.now(), Flow.LIGHT, true)) }
            ready(model)
            assertTrue(model.entries.any { it.date == LocalDate.now() && it.periodStart })
            compose.onNodeWithText("TEST SANDBOX").assertIsDisplayed()
            screenshot("developer-today")
            compose.onNodeWithText("Today, noted.").performClick()
            compose.onNodeWithText("Period started this day").assertExists()
            compose.onNodeWithText("Cancel").performClick()
            compose.onNodeWithText("Calendar", useUnmergedTree = true).performClick()
            compose.onNodeWithText("Your calendar.").assertIsDisplayed()
            compose.onNodeWithText("Browse logged months").performClick()
            val previousMonth = java.time.YearMonth.now().minusMonths(1)
            compose.onNodeWithText(previousMonth.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy")) + " ·", substring = true).performClick()
            compose.onNodeWithText(previousMonth.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy"))).assertIsDisplayed()
            screenshot("developer-calendar")
            compose.onNodeWithContentDescription("Return calendar to today").performClick()
            compose.onNodeWithContentDescription("Next month").performClick()
            compose.onNodeWithText("Log this day").performScrollTo().assertIsEnabled().performClick()
            compose.onNodeWithText("Medium", useUnmergedTree = true).performClick()
            compose.onNodeWithContentDescription("Period started this day").performClick()
            compose.onNodeWithText("Save entry").performClick()
            ready(model)
            val future = java.time.YearMonth.now().plusMonths(1).atDay(1)
            assertTrue(model.entries.any { it.date == future && it.periodStart })
            compose.runOnUiThread { model.reload() }
            ready(model)
            assertTrue(model.entries.any { it.date == future && it.periodStart })
            compose.onNodeWithText("Your data", useUnmergedTree = true).performClick()
            compose.onNodeWithText("Emoji preview").performScrollTo()
            compose.onNodeWithText("🌼 Ovulation").performScrollTo().assertIsDisplayed()
            screenshot("developer-emojis")
            val early = DayEntry(LocalDate.now().minusDays(10), Flow.MEDIUM, true)
            compose.runOnUiThread { model.save(early) }
            ready(model)

            assertTrue(model.entries.contains(early))
            compose.runOnUiThread { model.delete(early) }
            ready(model)
            compose.runOnUiThread { model.chooseDeveloperMode(false) }
            ready(model)
            assertEquals(original, model.entries)
            assertEquals(duration, model.periodDays)
        } finally {
            compose.runOnUiThread {
                if (model.developerMode && !model.busy) model.chooseDeveloperMode(false)
                if (!model.allowScreenshots) compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            ready(model)
        }
    }
}
