package dev.noobiegg.cyclekeep

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.runtime.mutableStateOf
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

/** Listens locally while the user has opted in. Never wakes the display or shows on the lock screen. */
class UnlockService : Service() {
    companion object {
        private const val CHANNEL = "daily-check-in"
        private const val STOP = "cyclekeep.stopUnlock"
        private const val BOOT = "cyclekeep.boot"
        internal const val STATUS_ID = 70

        private fun prefs(context: Context) = context.getSharedPreferences("daily-window", MODE_PRIVATE)

        // Developer mode ends on process death. Keep its one-shot request in memory too.
        private val testForecast = mutableStateOf<PeriodForecast?>(null)
        internal val testPending get() = testForecast.value != null

        internal fun requestTest(context: Context, forecast: PeriodForecast): Boolean {
            testForecast.value = forecast
            if (resumeIfEnabled(context)) return true
            testForecast.value = null
            return false
        }

        internal fun cancelTest(context: Context) {
            testForecast.value = null
            if (!enabled(context)) context.stopService(Intent(context, UnlockService::class.java))
        }

        private fun needed(context: Context) = enabled(context) || testPending

        fun enabled(context: Context) = prefs(context).getBoolean("enabled", false)

        fun setEnabled(context: Context, enabled: Boolean): Boolean {
            if (enabled && !Settings.canDrawOverlays(context)) return false
            prefs(context).edit { putBoolean("enabled", enabled) }
            if (!enabled) {
                context.stopService(Intent(context, UnlockService::class.java))
                return true
            }
            if (resumeIfEnabled(context)) return true
            prefs(context).edit { putBoolean("enabled", false) }
            return false
        }

        fun resumeIfEnabled(context: Context, boot: Boolean = false): Boolean {
            if (!needed(context) || !Settings.canDrawOverlays(context)) return false
            return runCatching {
                val intent = Intent(context, UnlockService::class.java)
                if (boot) intent.action = BOOT
                ContextCompat.startForegroundService(context, intent)
                true
            }.getOrDefault(false)
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var unlockCheck: Job? = null
    private var pending: Job? = null
    private var window: CheckInWindow? = null

    private val events = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            when (intent.action) {
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> awaitUnlock()
                Intent.ACTION_SCREEN_OFF -> dismiss()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Daily window", NotificationManager.IMPORTANCE_LOW))
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val stop = PendingIntent.getService(this, 0, Intent(this, UnlockService::class.java).setAction(STOP), flags)
        val open = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), flags)
        startForeground(STATUS_ID, Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_reminder)
            .setContentTitle(if (enabled(this)) "Daily check-in is on" else "Unlock test is on")
            .setContentText(if (enabled(this)) "Waiting for the first unlock of the day." else "Waiting for the next unlock.")
            .setVisibility(Notification.VISIBILITY_SECRET)
            .setOngoing(true)
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "Stop", stop).build())
            .build())
        ContextCompat.registerReceiver(this, events, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(Intent.ACTION_SCREEN_OFF)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == STOP || !needed(this) || !Settings.canDrawOverlays(this)) {
            prefs(this).edit { putBoolean("enabled", false) }
            testForecast.value = null
            stopSelf()
            return START_NOT_STICKY
        }
        // Credential-protected boot completion can follow the first unlock broadcast.
        if (intent?.action == BOOT) awaitUnlock()
        return START_STICKY
    }

    private fun unlocked(): Boolean {
        val keyguard = getSystemService(KeyguardManager::class.java)
        return getSystemService(PowerManager::class.java).isInteractive &&
            !keyguard.isKeyguardLocked && !keyguard.isDeviceLocked
    }

    private fun skipUnlock() =
        !testPending && (!enabled(this) ||
            prefs(this).getLong("lastShown", Long.MIN_VALUE) == LocalDate.now().toEpochDay())

    private fun awaitUnlock() {
        if (skipUnlock()) return
        unlockCheck?.cancel()
        unlockCheck = scope.launch {
            // Samsung can still report the keyguard during the wake transition. Watch only
            // this transition. USER_PRESENT starts a fresh check even after a long lock.
            for (wait in listOf(0L, 150L, 300L, 500L, 1000L, 2000L, 4000L, 8000L, 16000L)) {
                delay(wait)
                if (unlocked()) {
                    onUnlock()
                    return@launch
                }
            }
        }
    }

    private fun onUnlock() {
        val today = LocalDate.now()
        if (!needed(this) || !Settings.canDrawOverlays(this)) {
            setEnabled(this, false)
            return
        }
        if (pending?.isActive == true || window != null || !unlocked() || skipUnlock()) return
        val test = testForecast.value
        pending = scope.launch {
            val result = test ?: withContext(Dispatchers.IO) {
                runCatching { CycleReminders(this@UnlockService).personalForecast(today) }.getOrNull()
            } ?: return@launch
            if (!needed(this@UnlockService) || !unlocked() || LocalDate.now() != today) return@launch
            if (test !== testForecast.value) return@launch
            val popup = CheckInWindow(this@UnlockService)
            if (!popup.show(today, result, test != null, ::dismiss)) return@launch
            window = popup
            if (test != null) testForecast.value = null
            else prefs(this@UnlockService).edit { putLong("lastShown", today.toEpochDay()) }
            delay(60_000)
            dismiss()
        }
    }

    private fun dismiss() {
        unlockCheck?.cancel()
        pending?.cancel()
        window?.close()
        window = null
        if (!needed(this)) stopSelf()
    }

    override fun onDestroy() {
        unregisterReceiver(events)
        dismiss()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent) = null
}
