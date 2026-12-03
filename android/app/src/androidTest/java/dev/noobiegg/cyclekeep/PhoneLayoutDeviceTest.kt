package dev.noobiegg.cyclekeep

import androidx.compose.ui.graphics.asAndroidBitmap
import android.graphics.Bitmap
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.io.File

class PhoneLayoutDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private fun ready(model: TrackerViewModel) { compose.waitUntil(10000) { !model.busy }; compose.waitForIdle() }
    private fun capture(name: String) {
        compose.waitForIdle()
        compose.runOnUiThread { compose.activity.window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
        InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        Thread.sleep(350)
        val bitmap = compose.onRoot().captureToImage().asAndroidBitmap()
        val dir = File(compose.activity.getExternalFilesDir(null), "phone-checks").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }

    }
    @Test fun phoneScreensAndLargeText() {
        val model = ViewModelProvider(compose.activity)[TrackerViewModel::class.java]
        ready(model)
        val original = model.entries.toList()
        val theme = model.theme
        try {
            compose.runOnUiThread { model.chooseDeveloperMode(true) }
            ready(model)
            compose.runOnUiThread { model.loadSamples() }
            ready(model)
            capture("today")
            compose.onNodeWithText("Cycles", useUnmergedTree = true).performClick()
            capture("cycles")
            compose.onNodeWithText("History", useUnmergedTree = true).performClick()
            capture("history")
            compose.onNodeWithText("Settings", useUnmergedTree = true).performClick()
            capture("settings")
            compose.runOnUiThread { model.chooseTheme("Light") }
            compose.onNodeWithText("Today", useUnmergedTree = true).performClick()
            capture("today-light")
            compose.runOnUiThread {
                compose.activity.setContent {
                    val density = LocalDensity.current
                    CompositionLocalProvider(LocalDensity provides Density(density.density, 1.5f)) {
                        CyclekeepTheme(model.theme) { TrackerApp(model) }
                    }
                }
            }
            compose.waitForIdle()
            capture("today-large-text")
            compose.onNodeWithText("Save today").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Cycles", useUnmergedTree = true).performClick()
            capture("cycles-large-text")
            compose.onNodeWithText("Edit this day").performScrollTo().assertIsDisplayed()
        } finally {
            compose.runOnUiThread { model.chooseTheme(theme); if (!model.busy && model.developerMode) model.chooseDeveloperMode(false) }
            ready(model)
            assertEquals(original, model.entries)
            compose.runOnUiThread { if (!model.allowScreenshots) compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_SECURE) }
        }
    }
}
