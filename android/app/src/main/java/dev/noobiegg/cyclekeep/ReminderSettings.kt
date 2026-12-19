package dev.noobiegg.cyclekeep

import android.Manifest
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.net.toUri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

@Composable
private fun reminderPermission(model: TrackerViewModel, onGranted: () -> Unit): () -> Unit {
    val context = LocalContext.current
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        model.checkReminderPermission()
        if (model.remindersAllowed) onGranted()
    }
    return {
        model.checkReminderPermission()
        when {
            model.remindersAllowed -> onGranted()
            Build.VERSION.SDK_INT >= 33 && context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
                PackageManager.PERMISSION_GRANTED -> request.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> context.startActivity(notificationSettings(context.packageName))
        }
    }
}

private fun notificationSettings(packageName: String) = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)

@Composable
internal fun ReminderSummary(model: TrackerViewModel) {
    val estimate = model.forecast?.nextStart
    val next = model.reminderPlan.upcoming(estimate, ZonedDateTime.now()).values.firstOrNull()
    val message = when {
        !model.remindersAllowed -> "Notifications are blocked in Android settings."
        estimate == null -> "Reminders start after four completed cycles."
        next == null -> "No more reminders scheduled for this estimate."
        else -> "Next reminder around ${next.format(DateTimeFormatter.ofPattern("h a · d MMM yyyy"))}"
    }
    Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReminderSettings(model: TrackerViewModel) {
    val context = LocalContext.current
    val plan = model.reminderPlan
    val enable = reminderPermission(model) { model.chooseReminders(plan.copy(enabled = true)) }
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Next period", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif)
            if (model.developerMode) {
                Text("Examples only. Test cycles never schedule personal reminders.", style = MaterialTheme.typography.bodyMedium)
            } else {
                SettingSwitch("Cycle reminders", "Show estimated dates on your unlocked phone. Alerts are hidden on the lock screen.",
                    plan.enabled) { enabled ->
                    if (enabled) enable() else model.chooseReminders(plan.copy(enabled = false))
                }
                if (plan.enabled) {
                    Text("Remind me", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReminderStage.entries.forEach { stage ->
                            val selected = stage in plan.stages
                            FilterChip(selected, onClick = {
                                val stages = if (selected) plan.stages - stage else plan.stages + stage
                                model.chooseReminders(plan.copy(stages = stages))
                            }, enabled = !selected || plan.stages.size > 1, label = { Text(stage.label) })
                        }
                    }
                    Text("Local time", style = MaterialTheme.typography.titleSmall)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for ((hour, label) in listOf(9 to "9 AM", 14 to "2 PM", 19 to "7 PM")) {
                            FilterChip(plan.hour == hour, onClick = { model.chooseReminders(plan.copy(hour = hour)) },
                                label = { Text(label) })
                        }
                    }
                    ReminderSummary(model)
                    Text("Android may delay alerts. Logging a new start replaces future reminders.",
                        style = MaterialTheme.typography.bodySmall)
                }
            }
            OutlinedButton(onClick = { model.example = ReminderStage.FIVE }, modifier = Modifier.fillMaxWidth()) {
                Text("Preview notifications")
            }
            if (!model.developerMode) {
                HorizontalDivider()
                DailyWindowSettings(model)
            }
            if (!model.remindersAllowed) {
                TextButton(onClick = { context.startActivity(notificationSettings(context.packageName)) }) {
                    Text("Android notification settings")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ReminderExampleDialog(model: TrackerViewModel) {
    val stage = model.example ?: return
    val send = reminderPermission(model) { model.sendExample(stage) }
    AlertDialog(
        onDismissRequest = { model.example = null },
        title = { Text("Notification examples") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReminderStage.entries.forEach { choice ->
                        FilterChip(choice == stage, onClick = { model.example = choice }, label = { Text(choice.label) })
                    }
                }
                Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Cyclekeep  ·  Example", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelMedium)
                        Text(stage.title, style = MaterialTheme.typography.titleMedium)
                        Text(stage.body(model.today.minusDays(stage.days)))
                    }
                }
                Text("These dates are fictional. Sending an example won’t change your history or enable reminders.",
                    style = MaterialTheme.typography.bodySmall)
                if (!model.remindersAllowed) Text("Allow notifications to see a pop-up on your phone.",
                    style = MaterialTheme.typography.bodySmall)
            }
        },
        confirmButton = { Button(onClick = send) { Text("Send example") } },
        dismissButton = { TextButton(onClick = { model.example = null }) { Text("Close") } },
    )
}

@Composable
private fun DailyWindowSettings(model: TrackerViewModel) {
    val context = LocalContext.current
    var preview by remember { mutableStateOf(false) }
    val overlay = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        model.chooseDailyWindow(true)
    }
    SettingSwitch("First unlock of the day",
        "Show a private check-in window over other apps after you unlock. This runs in the background with a Stop control.",
        model.dailyWindow) { enabled ->
        if (!enabled || Settings.canDrawOverlays(context)) {
            model.chooseDailyWindow(enabled)
        } else {
            overlay.launch(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, "package:${context.packageName}".toUri()))
        }
    }
    if (model.dailyWindow) {
        var pending by remember { mutableStateOf(UnlockService.testPending(context)) }
        var failed by remember { mutableStateOf(false) }
        DisposableEffect(context) {
            val prefs = UnlockService.prefs(context)
            val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
                if (key == UnlockService.TEST_NEXT) pending = UnlockService.testPending(context)
                if (key == "enabled") model.checkReminderPermission()
            }
            prefs.registerOnSharedPreferenceChangeListener(listener)
            onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
        }
        OutlinedButton(onClick = {
            failed = !UnlockService.requestTest(context, !pending)
        }, modifier = Modifier.fillMaxWidth()) {
            Text(if (pending) "Cancel unlock test" else "Test on next unlock")
        }
        if (pending) {
            Text("Lock and unlock your device to see the window once. Your daily schedule stays the same.",
                style = MaterialTheme.typography.bodySmall)
        } else if (failed) {
            Text("Couldn’t start the test. Check Appear on top and try again.", color = MaterialTheme.colorScheme.error)
        }
    }
    TextButton(onClick = { preview = true }) { Text("Preview daily window") }
    if (preview) {
        Dialog(onDismissRequest = { preview = false }) {
            DailyCard(model.today, model.forecast ?: PeriodForecast(0), { preview = false }, { preview = false })
        }
    }
}
