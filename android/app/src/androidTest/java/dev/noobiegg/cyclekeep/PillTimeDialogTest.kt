package dev.noobiegg.cyclekeep

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.core.content.edit
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import java.time.LocalTime

class PillTimeDialogTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private fun tap(label: String) = compose.onNodeWithText(label).performClick()

    @OptIn(ExperimentalTestApi::class)
    @Test fun keypadReplacesOnlyTheDialAndKeepsTheSelectedTime() {
        val prefs = compose.activity.getSharedPreferences("appearance", 0)
        val previous = prefs.getBoolean("pillClock24Hour", true)
        val previousCursor = prefs.getBoolean("pillKeypadCursor", true)
        prefs.edit {
            putBoolean("pillClock24Hour", false)
            putBoolean("pillKeypadCursor", true)
        }
        try {
            var result: LocalTime? = null
            compose.setContent {
                CyclekeepTheme("Light") {
                    CareTimeDialog("Pill time", LocalTime.MIDNIGHT, reduceMotion = false, dismiss = {}) { result = it }
                }
            }
            val hour = compose.onNodeWithText("Hour")
            val minute = compose.onNodeWithText("Minute")
            val save = compose.onNodeWithText("Set time")
            val pm = compose.onNodeWithText("PM")
            val am = compose.onNodeWithText("AM")
            val fixed = listOf(hour, minute, am, pm, save, compose.onNodeWithText(":"))
            fun bounds() = fixed.map { it.fetchSemanticsNode().boundsInRoot }
            compose.onNodeWithText("Midnight").assertIsDisplayed()
            val original = bounds()
            compose.onNodeWithText("Keypad cursor").assertDoesNotExist()
            tap("Use keypad")
            compose.onNodeWithContentDescription("12 o'clock").assertDoesNotExist()
            assertEquals(original, bounds())
            pm.performClick()
            compose.onNodeWithText("Noon").assertIsDisplayed()
            compose.onNodeWithText("Hour", useUnmergedTree = true).performClick()
            tap("1")
            tap("3")
            save.assertIsNotEnabled()
            compose.onNodeWithContentDescription("Backspace").performClick()
            tap("2")
            minute.assertIsSelected()
            tap("6")
            tap("0")
            save.assertIsNotEnabled()
            tap("00")
            save.assertIsEnabled()
            compose.onNodeWithText("Hour", useUnmergedTree = true).performClick()
            hour.performKeyInput { pressKey(Key.P); pressKey(Key.Nine) }
            hour.assertTextContains("9")
            compose.onNodeWithText("Minute", useUnmergedTree = true).performClick()
            tap("3")
            tap("0")
            assertEquals(original, bounds())
            pm.performTouchInput { swipeLeft() }
            am.assertIsSelected()
            am.performTouchInput { swipeRight() }
            pm.assertIsSelected()
            tap("Use 24-hour format")
            hour.assertTextContains("21")
            am.performClick()
            hour.assertTextContains("09")
            pm.performClick()
            hour.assertTextContains("21")
            tap("Use dial")
            compose.onNodeWithContentDescription("30 minutes").assertIsSelected()
            compose.onNodeWithContentDescription("45 minutes").performClick()
            tap("Use keypad")
            minute.assertTextContains("45")
            val cursor = compose.onNodeWithText("Keypad cursor")
            cursor.assertIsOn()
            val digits = compose.onNodeWithText("45", useUnmergedTree = true)
            digits.performTouchInput { click(center) }
            tap("7")
            minute.assertTextContains("47")
            compose.onNodeWithText("47", useUnmergedTree = true).performTouchInput {
                swipe(center, Offset(width * 0.15f, centerY))
            }
            tap("2")
            minute.assertTextContains("27")
            compose.onNodeWithContentDescription("Backspace").performClick()
            minute.assertTextContains("7")
            tap("1")
            minute.assertTextContains("17")
            cursor.performClick()
            cursor.assertIsOff()
            minute.performClick()
            tap("4")
            tap("5")
            minute.assertTextContains("45")
            assertEquals(original, bounds())
            save.performClick()
            compose.runOnIdle { assertEquals(LocalTime.of(21, 45), result) }
        } finally {
            prefs.edit {
                putBoolean("pillClock24Hour", previous)
                putBoolean("pillKeypadCursor", previousCursor)
            }
        }
    }
}
