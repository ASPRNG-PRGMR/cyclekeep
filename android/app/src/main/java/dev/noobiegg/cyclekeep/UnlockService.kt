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

        internal fun prefs(context: Context) = context.getSharedPreferences("daily-window", MODE_PRIVATE)

        internal const val TEST_NEXT = "testNextUnlock"

        internal fun testPending(context: Context) = prefs(context).getBoolean(TEST_NEXT, false)

        internal fun requestTest(context: Context, requested: Boolean): Boolean {
            if (requested && !resumeIfEnabled(context)) return false
            prefs(context).edit { putBoolean(TEST_NEXT, requested) }
            return true
        }

        fun enabled(context: Context) = prefs(context).getBoolean("enabled", false)

        fun setEnabled(context: Context, enabled: Boolean): Boolean {
            if (enabled && !Settings.canDrawOverlays(context)) return false
            prefs(context).edit {
                putBoolean("enabled", enabled)
                if (!enabled) remove(TEST_NEXT)
            }
            if (!enabled) {
                context.stopService(Intent(context, UnlockService::class.java))
                return true
            }
            if (resumeIfEnabled(context)) return true
            prefs(context).edit { putBoolean("enabled", false) }
            return false
        }

        fun resumeIfEnabled(context: Context, boot: Boolean = false): Boolean {
            if (!enabled(context) || !Settings.canDrawOverlays(context)) return false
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
            .setContentTitle("Daily check-in is on")
            .setContentText("Waiting for the first unlock of the day.")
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
        if (intent?.action == STOP || !enabled(this) || !Settings.canDrawOverlays(this)) {
            prefs(this).edit { putBoolean("enabled", false); remove(TEST_NEXT) }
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
        !testPending(this) &&
        prefs(this).getLong("lastShown", Long.MIN_VALUE) == LocalDate.now().toEpochDay()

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
        if (!enabled(this) || !Settings.canDrawOverlays(this)) {
            setEnabled(this, false)
            return
        }
        if (pending?.isActive == true || window != null || !unlocked() || skipUnlock()) return
        val testing = testPending(this)
        pending = scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { CycleReminders(this@UnlockService).personalForecast(today) }.getOrNull()
            } ?: return@launch
            if (!enabled(this@UnlockService) || !unlocked() || LocalDate.now() != today) return@launch
            if (testing != testPending(this@UnlockService)) return@launch
            val popup = CheckInWindow(this@UnlockService)
            if (!popup.show(today, result, ::dismiss)) return@launch
            window = popup
            prefs(this@UnlockService).edit {
                if (testing) remove(TEST_NEXT) else putLong("lastShown", today.toEpochDay())
            }
            delay(60_000)
            dismiss()
        }
    }

    private fun dismiss() {
        unlockCheck?.cancel()
        pending?.cancel()
        window?.close()
        window = null
    }

    override fun onDestroy() {
        unregisterReceiver(events)
        dismiss()
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent) = null
}
