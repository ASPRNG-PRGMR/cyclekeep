package dev.noobiegg.cyclekeep

import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.graphics.Bitmap
import android.view.WindowManager
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.test.platform.app.InstrumentationRegistry
import java.io.File
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class ReminderDeviceTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()
    private val app get() = compose.activity.application
    private val manager get() = app.getSystemService(NotificationManager::class.java)
    private fun notification(id: Int) = manager.activeNotifications.firstOrNull { it.id == id }?.notification

    private fun ready(): TrackerViewModel {
        assumeTrue(app.packageName.endsWith(".forecastlab"))
        val tracker = ViewModelProvider(compose.activity)[TrackerViewModel::class.java]
        compose.waitUntil(15000) { !tracker.busy && tracker.forecast != null }
        assumeTrue(tracker.remindersAllowed)
        return tracker
    }

    @Test fun exampleDialogAndNotification() {
        val model = ready()
        val before = model.reminderPlan
        compose.onNodeWithText("Settings", useUnmergedTree = true).performClick()
        compose.onNodeWithText("Preview notifications").assertDoesNotExist()
        fun developerTop() = compose.onNodeWithContentDescription("Developer mode").getUnclippedBoundsInRoot().top
        fun backupTop() = compose.onNodeWithText("Keep a second copy").getUnclippedBoundsInRoot().top
        assertTrue(developerTop() > backupTop())
        compose.onNodeWithContentDescription("Developer mode").performScrollTo().performClick()
        compose.waitUntil(10000) { model.developerMode && !model.busy }
        compose.onNodeWithContentDescription("Developer mode").assertIsDisplayed()
        assertTrue(developerTop() < backupTop())
        compose.onNodeWithText("Preview notifications").performScrollTo().performClick()
        for (stage in ReminderStage.entries) {
            compose.onNodeWithText(stage.label).performClick()
            compose.onNodeWithText(stage.title).assertIsDisplayed()
        }
        compose.onNodeWithText("Send example").performClick()
        val id = CycleReminders.SAMPLE_ID + ReminderStage.FOLLOW_UP.ordinal
        compose.waitUntil(5000) { notification(id) != null }
        val note = requireNotNull(notification(id))
        assertEquals(Notification.VISIBILITY_SECRET, note.visibility)
        assertTrue(note.extras.getString(Notification.EXTRA_TITLE)!!.startsWith("Example"))
        assertEquals(before, model.reminderPlan)
        compose.onNodeWithContentDescription("Developer mode").performScrollTo().performClick()
        compose.waitUntil(10000) { !model.developerMode && !model.busy && notification(id) == null }
        compose.onNodeWithText("Preview notifications").assertDoesNotExist()
        compose.onNodeWithText("Cycle reminders").assertIsDisplayed()
        compose.onNodeWithContentDescription("Developer mode").assertIsNotDisplayed()
        assertTrue(developerTop() > backupTop())
    }

    /** Explicit demonstration only. Capture the synthetic dialog, never the notification shade. */
    @Test fun showExamples() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("showExamples") == "true")
        val model = ready()
        assumeTrue(model.entries.isEmpty())
        compose.runOnUiThread { model.chooseDeveloperMode(true) }
        compose.waitUntil(10000) { !model.busy }
        val allow = model.allowScreenshots
        try {
            compose.runOnUiThread {
                compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                model.setScreenshots(true)
            }
            compose.waitForIdle()
            for (stage in ReminderStage.entries) {
                compose.runOnUiThread { model.example = stage }
                compose.onNodeWithText(stage.title).assertIsDisplayed()
                compose.waitForIdle()
                val bitmap = compose.onNode(isDialog()).captureToImage().asAndroidBitmap()
                val directory = File(app.getExternalFilesDir(null), "examples").apply { mkdirs() }
                File(directory, "${stage.name}.png").outputStream().use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
            }
        } finally {
            compose.runOnUiThread {
                model.example = null
                model.setScreenshots(allow)
                compose.activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
        val reminders = CycleReminders(app)
        val service = manager
        for (stage in ReminderStage.entries) {
            assertTrue(reminders.preview(stage))
            compose.waitUntil(5000) {
                service.activeNotifications.any { it.id == CycleReminders.SAMPLE_ID + stage.ordinal }
            }
            Thread.sleep(4000)
        }
    }

    @Test fun allFourDeliveryAndDismissActions() {
        val model = ready()
        assumeTrue(model.entries.isEmpty() && !model.reminderPlan.enabled && !model.hasPrevious)
        val store = LocalStore(app)
        val original = model.reminderPlan
        val id = CycleReminders.LIVE_ID
        try {
            compose.runOnUiThread {
                compose.activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                model.chooseReminders(ReminderPlan(enabled = true, hour = 0))
            }
            for (stage in ReminderStage.entries) {
                val estimate = LocalDate.now().minusDays(stage.days)
                store.save((5L downTo 1L).map { DayEntry(estimate.minusDays(28 * it), Flow.UNKNOWN, true) })
                app.sendBroadcast(Intent(app, ReminderReceiver::class.java)
                    .setAction(CycleReminders.FIRE).putExtra("stage", stage.name))
                compose.waitUntil(10000) { notification(id) != null }
                val live = requireNotNull(notification(id))
                assertEquals(stage.title, live.extras.getString(Notification.EXTRA_TITLE))
                assertEquals(stage.body(estimate), live.extras.getString(Notification.EXTRA_TEXT))
                assertEquals(Notification.VISIBILITY_SECRET, live.visibility)
                live.actions.single { it.title.toString() == "Dismiss" }.actionIntent.send()
                compose.waitUntil(5000) { notification(id) == null }
            }
        } finally {
            compose.runOnUiThread { model.chooseReminders(original) }
            store.save(emptyList())
            manager.cancel(id)
        }
    }

    @Test fun recheckEncryptedStartsAndOpenConfirmation() {
        val model = ready()
        // Only seed a fresh, disposable lab installation.
        assumeTrue(model.entries.isEmpty() && !model.reminderPlan.enabled && !model.hasPrevious)
        val original = model.reminderPlan
        val store = LocalStore(app)
        val today = LocalDate.now()
        val history = (5L downTo 1L).map { DayEntry(today.minusDays(it * 28), Flow.UNKNOWN, true) }
        val id = CycleReminders.LIVE_ID
        try {
            store.save(history)
            compose.runOnUiThread { model.reload() }
            compose.waitUntil(10000) { !model.busy && model.forecast?.nextStart == today }
            compose.onNodeWithText("Your period may start today").performScrollTo().assertIsDisplayed()
            compose.onNodeWithText("Settings", useUnmergedTree = true).performClick()
            compose.onNodeWithContentDescription("Cycle reminders").performScrollTo().performClick()
            compose.onNodeWithText("7 PM").performScrollTo().performClick()
            assertTrue(model.reminderPlan.enabled)
            assertEquals(19, model.reminderPlan.hour)
            compose.runOnUiThread { model.chooseReminders(model.reminderPlan.copy(hour = 0)) }
            val intent = Intent(app, ReminderReceiver::class.java).setAction(CycleReminders.FIRE)
                .putExtra("stage", ReminderStage.TODAY.name)
            // Simulate Android delivering today's alarm without changing the phone clock.
            app.sendBroadcast(intent)
            compose.waitUntil(10000) { notification(id) != null }
            val live = requireNotNull(notification(id))
            assertEquals(Notification.VISIBILITY_SECRET, live.visibility)
            assertEquals(ReminderStage.TODAY.title, live.extras.getString(Notification.EXTRA_TITLE))
            assertEquals("Log start", live.actions.first().title.toString())
            compose.onNodeWithText("Cycles", useUnmergedTree = true).performClick()
            val past = history.last().date.format(DateTimeFormatter.ofPattern("d MMM yyyy"))
            compose.onNodeWithContentDescription("Edit $past").performScrollTo().performClick()
            compose.onNodeWithText("Revisit your day").assertIsDisplayed()
            live.actions.first().actionIntent.send()
            compose.waitUntil(10000) { model.openCheckIn }
            compose.onNodeWithText("Revisit your day").assertIsDisplayed()
            compose.onNodeWithText("Cancel").performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithText("Log your day").fetchSemanticsNodes().isNotEmpty() }
            compose.onNode(hasContentDescription("Period started this day") and hasAnyAncestor(isDialog())).assertIsOn()
            assertEquals(history, store.load())
            compose.waitUntil(5000) { notification(id) == null }
            CycleReminders(app).handle(intent)
            compose.waitUntil(5000) { notification(id) != null }
            compose.onNodeWithText("Save entry").performClick()
            compose.waitUntil(12000) { !model.busy && model.forecast?.nextStart == today.plusDays(28) }
            compose.waitUntil(5000) { notification(id) == null }
            CycleReminders(app).handle(intent)
            assertNull(notification(id))
            compose.runOnUiThread { model.chooseReminders(original) }
            assertFalse(CycleReminders(app).read().enabled)
        } finally {
            compose.runOnUiThread { model.chooseReminders(original) }
            store.save(emptyList())
            manager.cancel(id)
        }
    }
}
