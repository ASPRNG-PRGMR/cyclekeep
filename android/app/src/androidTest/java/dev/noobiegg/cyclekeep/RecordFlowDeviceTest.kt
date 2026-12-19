package dev.noobiegg.cyclekeep

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Run only on an empty test installation. Never changes an existing user history. */
@RunWith(AndroidJUnit4::class)
class RecordFlowDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun saveRecreateEditAndDeletePersistThroughTheRealUi() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val store = LocalStore(context)
        assumeTrue("Use an empty test installation", store.load().isEmpty())
        try {
            compose.onNodeWithText("Log this day").performScrollTo().performClick()
            compose.onNodeWithText("Medium", useUnmergedTree = true).performClick()
            compose.onNodeWithContentDescription("Period started this day").performClick()
            compose.onNodeWithText("Pain, symptoms & note").performScrollTo().performClick()
            compose.onNodeWithText("A small note (optional)").performScrollTo().performTextInput("SYNTHETIC UI CHECK")
            compose.onNodeWithText("Save today").performScrollTo().assertIsEnabled().performClick()
            compose.waitUntil(5000) { store.load().size == 1 }
            assertTrue(store.load().single().periodStart)
            assertEquals("SYNTHETIC UI CHECK", store.load().single().note)
            compose.activityRule.scenario.recreate()
            compose.onNodeWithText("Edit this day").performScrollTo().performClick()
            compose.onNodeWithText("Light").assertIsDisplayed().performClick().assertIsSelected()
            compose.onNodeWithText("Save today").performScrollTo().assertIsEnabled().performClick()
            compose.waitUntil(5000) { store.load().single().flow == Flow.LIGHT }
            compose.onNodeWithText("Edit this day").performScrollTo().performClick()
            compose.onNodeWithText("Delete entry").performScrollTo().performClick()
            compose.onNode(hasText("Delete entry") and hasAnyAncestor(isDialog())).performClick()
            compose.waitUntil(5000) { store.load().isEmpty() }
        } finally {
            compose.waitForIdle()
            // The entry above is synthetic, and the precondition guarantees no existing records.
            store.save(emptyList())
        }
    }
}
