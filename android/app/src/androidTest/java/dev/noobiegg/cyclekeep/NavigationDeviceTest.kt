package dev.noobiegg.cyclekeep

import android.graphics.Bitmap
import android.view.WindowManager
import androidx.lifecycle.ViewModelProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.time.format.DateTimeFormatter

/** Navigation smoke only; it does not add, delete, or export user records. */
@RunWith(AndroidJUnit4::class)
class NavigationDeviceTest : TrackerDeviceTest() {

    @Test fun navigationPillGlidesAcrossTabs() {
        fun pill() = compose.onNodeWithTag("navigation-pill").fetchSemanticsNode().boundsInRoot
        val start = pill()
        compose.mainClock.autoAdvance = false
        try {
            compose.onNodeWithText("Settings").performClick()
            compose.mainClock.advanceTimeBy(112)
            val moving = pill()
            compose.mainClock.advanceTimeBy(320)
            val end = pill()
            check(moving.center.x > minOf(start.center.x, end.center.x))
            check(moving.center.x < maxOf(start.center.x, end.center.x))
            check(moving.width > start.width && moving.height < start.height)
            check(end.width == start.width && end.height == start.height)
            compose.onNode(hasText("Settings") and hasClickAction()).assertIsSelected()
        } finally {
            compose.mainClock.autoAdvance = true
        }
    }

    private fun screenshot(name: String) {
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        Thread.sleep(400)
        val bitmap = InstrumentationRegistry.getInstrumentation().uiAutomation.takeScreenshot()
        val directory = File(compose.activity.getExternalFilesDir(null), "ui-checks").apply { mkdirs() }
        File(directory, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    @Test fun nativeScreensNavigateAndEntryCanBeCancelled() {
        compose.waitForIdle()
        val model = ViewModelProvider(compose.activity)[TrackerViewModel::class.java]
        compose.runOnUiThread { model.setScreenshots(true) }
        try {
            compose.onAllNodes(SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab)).assertCountEquals(4)
            compose.onNodeWithText("Cycles").assertIsSelected()
            compose.onNodeWithTag("month-picker").assertIsDisplayed()
            compose.onNodeWithText("How are you today?").assertDoesNotExist()
            compose.onNodeWithText("Pills & plans").assertExists()
            screenshot("calendar")
            compose.onNodeWithText("Log this day").performScrollTo().performClick()
            compose.onNodeWithText("How are you today?").assertIsDisplayed()
            compose.onNodeWithText("Medium").performClick().assertIsSelected()
            compose.onNodeWithText("Period started this day").assertIsDisplayed()
            screenshot("entry")
            compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.onNodeWithTag("month-picker").assertIsDisplayed()
            compose.onNodeWithContentDescription("Next month").performClick()
            compose.onNodeWithText("Log this day").assertIsNotEnabled()
            repeat(2) { compose.onNodeWithContentDescription("Previous month").performClick() }
            val past = model.today.minusMonths(1).withDayOfMonth(15)
            val fullDate = past.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy"))
            compose.onNodeWithContentDescription(fullDate, substring = true).performClick()
            // The calendar waits for a possible second tap before selecting a date.
            compose.waitUntil(2000) { compose.onAllNodesWithText(fullDate).fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithContentDescription(fullDate, substring = true).assertIsSelected()
            compose.onNodeWithText("Log this day").performScrollTo().performClick()
            compose.onNodeWithText(fullDate).assertIsDisplayed()
            compose.onNodeWithText("How was your day?").assertIsDisplayed()
            compose.onNodeWithText("Medium").assertIsNotSelected()
            compose.onNodeWithText("Cycles").performClick()
            compose.onNodeWithTag("month-picker").assertIsDisplayed()
            compose.onNodeWithContentDescription(fullDate, substring = true).assertIsSelected()
            compose.onNodeWithText("Pills & plans").performScrollTo().performClick()
            val shortDate = past.format(DateTimeFormatter.ofPattern("d MMM yyyy"))
            compose.onNodeWithText("Checklist day · $shortDate").performScrollTo().assertIsDisplayed()
            compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.onNodeWithContentDescription(fullDate, substring = true).assertIsSelected()
            compose.onNodeWithText("History", useUnmergedTree = true).performClick()
            compose.onNodeWithText("A history that stays.").assertIsDisplayed()
            compose.onNodeWithText("Care").performClick().assertIsSelected()
            compose.onNodeWithText("Care & plans").assertIsDisplayed()
            compose.onNodeWithText("‹ Back").assertDoesNotExist()
            compose.onNodeWithText("A little care, day by day").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Add pill plan").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("🩺 Visits").performScrollTo().performClick()
            compose.onNodeWithText("Add appointment").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Care & plans").performScrollTo()
            screenshot("care")
            compose.onNodeWithText("Settings", useUnmergedTree = true).performClick()
            compose.onNodeWithText("Export encrypted backup").performScrollTo().assertIsDisplayed()
            screenshot("data")
            compose.onNodeWithText("Export encrypted backup").performClick()
            compose.onNodeWithText("Protect your backup").assertIsDisplayed()
            compose.onNodeWithText("Choose backup location").assertIsEnabled()
            compose.onNodeWithText("Cancel").performClick()
            compose.onNodeWithText("Care & plans").performScrollTo().performClick()
            compose.onNodeWithText("Care").assertIsSelected()
            compose.onNodeWithText("Add pill plan").performScrollTo().assertIsDisplayed()
            compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
            compose.onNodeWithText("App updates").performScrollTo().assertIsDisplayed()
        } finally {
            compose.runOnUiThread { model.setScreenshots(false) }
        }
    }
}
