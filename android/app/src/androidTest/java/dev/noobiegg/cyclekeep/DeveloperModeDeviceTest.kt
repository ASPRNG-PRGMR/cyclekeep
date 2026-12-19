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
    private fun ready(model: TrackerViewModel) { compose.waitUntil(10000) { !model.busy }; compose.waitUntil(10000) { model.message == null }; compose.waitForIdle() }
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
            compose.onNodeWithText("TEST").assertIsDisplayed()
            compose.onNodeWithText("Edit this day").performScrollTo().performClick()
            screenshot("developer-today")
            compose.onNodeWithText("Pain, symptoms & note").performScrollTo().performClick()
            compose.onNodeWithText("A small note (optional)").performScrollTo().performTextReplacement("INLINE SANDBOX CHECK")
            compose.onNodeWithText("Save today").performScrollTo().performClick()
            ready(model)
            assertEquals("INLINE SANDBOX CHECK", model.entries.find { it.date == LocalDate.now() }?.note)
            compose.onNodeWithText("History", useUnmergedTree = true).performClick()
            compose.onNodeWithText("Search notes or symptoms").performTextInput("no matching test phrase")
            compose.onNodeWithText("No matching days").assertExists()
            compose.onNodeWithText("Clear filters").performClick()
            compose.onNodeWithText("All phases ▾").performClick()
            compose.onNode(hasText("🌼 Ovulation") and hasAnyAncestor(isPopup())).performClick()
            compose.onNodeWithText("🌼 Ovulation ▾").assertExists()
            compose.onNodeWithText("Clear filters").performClick()
            compose.onNodeWithText("Cycles", useUnmergedTree = true).performClick()
            compose.onNodeWithTag("month-picker").performClick()
            compose.onNodeWithText("Year").performTextReplacement((LocalDate.now().year - 1).toString())
            compose.onNodeWithText("March").performScrollTo().performClick()
            compose.waitForIdle()
            compose.onNodeWithText("March ${LocalDate.now().year - 1} ▾").assertIsDisplayed()
            compose.onNodeWithContentDescription("Next month").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("April ${LocalDate.now().year - 1} ▾").assertIsDisplayed()
            compose.onNodeWithTag("month-pager").performTouchInput { swipeLeft() }
            compose.waitForIdle()
            compose.onNodeWithText("May ${LocalDate.now().year - 1} ▾").assertIsDisplayed()
            compose.onNodeWithTag("month-pager").performTouchInput { swipeRight() }
            compose.waitForIdle()
            compose.onNodeWithText("April ${LocalDate.now().year - 1} ▾").assertIsDisplayed()
            screenshot("developer-calendar")
            compose.onNodeWithContentDescription("Selected date. Double tap to return to today").performTouchInput { doubleClick() }
            compose.waitForIdle()
            compose.onNodeWithText(java.time.YearMonth.now().format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy")) + " ▾").assertIsDisplayed()
            compose.onNodeWithContentDescription("Next month").performClick()
            compose.waitForIdle()
            compose.onNodeWithText("Log this day").performScrollTo().assertIsEnabled().performClick()
            compose.onNodeWithText("Medium", useUnmergedTree = true).performClick()
            compose.onNodeWithContentDescription("Period started this day").performClick()
            CyclePhase.entries.forEach { phase ->
                compose.onNode(hasText(phase.display) and hasClickAction()).performScrollTo().performClick().assertIsSelected()
            }
            compose.onNode(hasText("🌼 Ovulation") and hasClickAction()).performScrollTo().performClick()
            compose.onNodeWithText("Save entry").performScrollTo().performClick()
            ready(model)
            compose.onNodeWithText("Edit this day").assertIsDisplayed()
            val future = java.time.YearMonth.now().plusMonths(1).atDay(1)
            assertTrue(model.entries.any { it.date == future && it.periodStart && it.phase == CyclePhase.OVULATION })
            compose.runOnUiThread { model.reload() }
            ready(model)
            assertTrue(model.entries.any { it.date == future && it.periodStart && it.phase == CyclePhase.OVULATION })
            compose.onNodeWithText("Settings", useUnmergedTree = true).performClick()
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
