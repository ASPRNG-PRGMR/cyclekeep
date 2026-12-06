package dev.noobiegg.cyclekeep

import android.graphics.Bitmap
import android.view.WindowManager
import androidx.lifecycle.ViewModelProvider
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Navigation smoke only; it does not add, delete, or export user records. */
@RunWith(AndroidJUnit4::class)
class NavigationDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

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
            compose.onNodeWithText("How are you today?").assertExists()
            compose.onNodeWithText("Care & plans").assertDoesNotExist()
            compose.onNodeWithText("A little care, day by day").assertDoesNotExist()
            screenshot("today")
            compose.onNodeWithText("Medium", useUnmergedTree = true).performClick()
            compose.onNodeWithText("Period started this day").assertIsDisplayed()
            screenshot("entry")
            compose.onNodeWithText("Cycles", useUnmergedTree = true).performClick()
            compose.onNodeWithTag("month-picker").assertIsDisplayed()
            compose.onNodeWithContentDescription("Previous month").performClick()
            compose.onNodeWithContentDescription("Next month").performClick()
            screenshot("calendar")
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
            compose.onNodeWithText("App updates").assertIsDisplayed()
        } finally {
            compose.runOnUiThread { model.setScreenshots(false) }
        }
    }
}
