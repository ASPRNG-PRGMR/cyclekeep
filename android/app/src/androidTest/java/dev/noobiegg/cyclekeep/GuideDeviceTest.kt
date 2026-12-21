package dev.noobiegg.cyclekeep

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import org.junit.Rule
import org.junit.Test

class GuideDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test fun tourAndSettings() {
        val model = ViewModelProvider(compose.activity)[TrackerViewModel::class.java]
        compose.waitUntil(10000) { !model.busy }
        if (model.tourPending) {
            compose.onNodeWithText("Pick a day").assertIsDisplayed()
            compose.onNodeWithText("Skip tour").performClick()
            compose.activityRule.scenario.recreate()
            compose.onNodeWithText("Skip tour").assertDoesNotExist()
        }
        compose.onNodeWithText("Settings").performClick()
        val appearance = compose.onNodeWithText("Make it yours").assertIsDisplayed()
        val updates = compose.onNodeWithText("App updates")
        check(appearance.getUnclippedBoundsInRoot().top < updates.getUnclippedBoundsInRoot().top)
        compose.onNodeWithText("Your pattern").assertDoesNotExist()
        compose.onNodeWithText("Info").assertIsDisplayed().performClick()
        compose.onNodeWithText("Version ${model.installedVersion()}").assertExists()
        compose.onNodeWithText("GitHub repository").assertHasClickAction()
        compose.onNodeWithText("Arnab on LinkedIn").assertHasClickAction()
        val guide = compose.onNodeWithText("How to use Cyclekeep").assertIsDisplayed()
        val close = compose.onNodeWithText("Close").assertIsDisplayed()
        val left = guide.fetchSemanticsNode().boundsInRoot
        val right = close.fetchSemanticsNode().boundsInRoot
        check(left.right < right.left && kotlin.math.abs(left.center.y - right.center.y) <= 1f)
        close.performClick()
        compose.onNodeWithText("Info").performClick()
        guide.performClick()
        val original = model.entries
        compose.onNodeWithText("Auto").performClick()
        compose.onNodeWithText("Pause").assertIsDisplayed()
        compose.mainClock.advanceTimeBy(5100)
        compose.onNodeWithText("Open your check-in").assertIsDisplayed()
        compose.onNodeWithText("Pause").performClick()
        compose.onNodeWithText("Auto").assertIsDisplayed()
        compose.onNodeWithText("Back").performClick()
        compose.onNodeWithText("Pick a day").assertIsDisplayed()
        compose.onNodeWithText("Auto").performClick()
        TourStep.entries.drop(1).forEach { step ->
            compose.mainClock.advanceTimeBy(5100)
            compose.onNodeWithText(step.heading).assertIsDisplayed()
        }
        compose.mainClock.advanceTimeBy(6000)
        compose.onNodeWithText("Adjust your usual lengths").assertIsDisplayed()
        compose.onNodeWithText("Done").performClick()
        compose.waitForIdle()
        check(model.entries == original)
        compose.onNodeWithText("Care").performClick()
        compose.onNodeWithText("Your pattern").performClick()
        compose.onNodeWithText("Usual cycle length").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Usual period length").performScrollTo().assertIsDisplayed()
    }
}
