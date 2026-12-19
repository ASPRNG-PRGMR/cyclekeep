package dev.noobiegg.cyclekeep

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import org.junit.Before
import org.junit.Rule

abstract class TrackerDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Before fun startAtCalendar() {
        val model = ViewModelProvider(compose.activity)[TrackerViewModel::class.java]
        compose.waitUntil(10000) { !model.busy }
        if (model.tourPending) compose.onNodeWithText("Skip tour").performClick()
    }
}
