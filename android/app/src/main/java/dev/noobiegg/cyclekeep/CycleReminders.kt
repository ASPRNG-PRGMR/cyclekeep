package dev.noobiegg.cyclekeep

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.ZonedDateTime

/** Device-local preferences and alarms. Pending intents contain only an action and stage. */
internal class CycleReminders(private val context: Context) {
    companion object {
        const val CHANNEL = "cycle-reminders"
        const val OPEN = "dev.noobiegg.cyclekeep.OPEN_CHECK_IN"
        const val EXAMPLE = "dev.noobiegg.cyclekeep.EXAMPLE"
        const val LIVE_ID = 40
        const val SAMPLE_ID = 50
        const val FIRE = "cyclekeep.fire"
        const val LATER = "cyclekeep.later"
        const val DISMISS = "cyclekeep.dismiss"
        private const val STAGE = "stage"
        private const val FLAGS = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT

        fun stage(intent: Intent) = ReminderStage.entries.find { it.name == intent.getStringExtra(STAGE) }
    }

    private val prefs = context.getSharedPreferences("reminders", Context.MODE_PRIVATE)
    private val notifications = context.getSystemService(NotificationManager::class.java)
    private val alarms = context.getSystemService(AlarmManager::class.java)

    fun read(): ReminderPlan {
        val stages = ReminderStage.entries.filter { prefs.getBoolean(it.name, true) }.toSet()
        return ReminderPlan(prefs.getBoolean("enabled", false), prefs.getInt("hour", 9), stages)
    }

    fun save(plan: ReminderPlan) = prefs.edit {
        putBoolean("enabled", plan.enabled)
        putInt("hour", plan.hour)
        ReminderStage.entries.forEach { putBoolean(it.name, it in plan.stages) }
    }

    fun allowed(): Boolean =
        (Build.VERSION.SDK_INT < 33 || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED) && notifications.areNotificationsEnabled() &&
            notifications.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

    private fun receiver(action: String, stage: ReminderStage, code: Int) = PendingIntent.getBroadcast(
        context, code, Intent(context, ReminderReceiver::class.java).setAction(action).putExtra(STAGE, stage.name), FLAGS
    )

    private fun alarm(stage: ReminderStage) = receiver(FIRE, stage, stage.ordinal)

    private fun schedule(at: ZonedDateTime, pending: PendingIntent) {
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at.toInstant().toEpochMilli(), pending)
    }

    fun clearPosted() {
        notifications.cancel(LIVE_ID)
        alarms.cancel(receiver(FIRE, ReminderStage.TODAY, LIVE_ID))
    }

    fun sync(estimate: LocalDate?, reset: Boolean = false) {
        val plan = read()
        val now = ZonedDateTime.now()
        val active = estimate != null && plan.enabled && allowed()
        val due = estimate?.let { plan.due(it, now.toLocalDate()) }
        if (reset || !active) clearPosted()
        val upcoming = plan.upcoming(estimate.takeIf { active }, now)
        for (stage in ReminderStage.entries) {
            val at = upcoming[stage]
            if (at != null) schedule(at, alarm(stage))
            // An inexact alarm due today may still be waiting for Android to deliver it.
            else if (reset || !active || due != stage) {
                alarms.cancel(alarm(stage))
            }
        }
    }

    private fun open(stage: ReminderStage, sample: Boolean): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).setAction(if (sample) EXAMPLE else OPEN)
            .putExtra(STAGE, stage.name)
        return PendingIntent.getActivity(context, stage.ordinal, intent, FLAGS)
    }

    fun clearExamples() {
        ReminderStage.entries.forEach { notifications.cancel(SAMPLE_ID + it.ordinal) }
    }

    fun preview(stage: ReminderStage) = post(stage, LocalDate.now().minusDays(stage.days), true)

    private fun post(stage: ReminderStage, estimate: LocalDate, sample: Boolean): Boolean {
        if (!allowed()) return false
        notifications.createNotificationChannel(
            NotificationChannel(CHANNEL, "Cycle reminders", NotificationManager.IMPORTANCE_HIGH)
        )
        val now = ZonedDateTime.now()
        val body = stage.body(estimate)
        val launch = open(stage, sample)
        val builder = Notification.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_reminder)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_SECRET)
            .setContentTitle(if (sample) "Example · ${stage.title}" else stage.title)
            .setContentText(body)
            .setStyle(Notification.BigTextStyle().bigText(body))
            .setContentIntent(launch)
            .setAutoCancel(true)
        if (sample) {
            builder.setTimeoutAfter(10 * 60_000L)
        } else {
            val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
            builder.setTimeoutAfter(midnight.toInstant().toEpochMilli() - now.toInstant().toEpochMilli())
            builder.addAction(Notification.Action.Builder(null, "Log start", launch).build())
            if (now.plusHours(2).isBefore(midnight)) {
                builder.addAction(Notification.Action.Builder(null, "In 2 hours", receiver(LATER, stage, LIVE_ID)).build())
            }
            builder.addAction(Notification.Action.Builder(null, "Dismiss", receiver(DISMISS, stage, LIVE_ID)).build())
        }
        notifications.notify(if (sample) SAMPLE_ID + stage.ordinal else LIVE_ID, builder.build())
        return true
    }

    fun personalForecast(today: LocalDate): PeriodForecast? {
        val store = LocalStore(context)
        val target = store.pendingUpdateTarget()
        if (target != null && context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode >= target) return null
        val starts = store.load().mapNotNull { if (it.periodStart) it.date else null }
        return PeriodForecaster.forecast(starts, today)
    }

    /** Re-read encrypted personal history before delivery, even if the app process was killed. */
    fun handle(intent: Intent) {
        if (intent.action == DISMISS) {
            notifications.cancel(LIVE_ID)
            return
        }
        val plan = read()
        if (!plan.enabled || !allowed()) return
        val now = ZonedDateTime.now()
        val today = now.toLocalDate()
        val estimate = personalForecast(today)?.nextStart
        if (intent.action != FIRE && intent.action != LATER) {
            if (read() == plan) sync(estimate)
            return
        }
        val stage = stage(intent) ?: return
        if (estimate == null || plan.due(estimate, today) != stage || read() != plan) return
        if (intent.action == LATER) {
            // The action may have sat in the notification panel for several hours.
            val later = minOf(now.plusHours(2), today.atTime(23, 59).atZone(now.zone))
            notifications.cancel(LIVE_ID)
            if (later.isAfter(now)) schedule(later, receiver(FIRE, stage, LIVE_ID))
        } else if (now.hour >= plan.hour) {
            post(stage, estimate, false)
        }
    }
}

class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
            CycleReminders.FIRE, CycleReminders.LATER, CycleReminders.DISMISS -> Unit
            else -> return
        }
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            UnlockService.resumeIfEnabled(context, boot = intent.action == Intent.ACTION_BOOT_COMPLETED)
        }
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                CycleReminders(context.applicationContext).handle(intent)
            } catch (_: Exception) {
                // A locked store or revoked permission must never expose a stale estimate.
            } finally {
                pending.finish()
            }
        }
    }
}
