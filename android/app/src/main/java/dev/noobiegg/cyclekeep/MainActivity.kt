package dev.noobiegg.cyclekeep

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.luminance
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {
    private val model: TrackerViewModel by viewModels()

    private val dateChanges = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = model.refreshToday()
    }

    override fun onStart() {
        super.onStart()
        ContextCompat.registerReceiver(this, dateChanges, IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStop() {
        unregisterReceiver(dateChanges)
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        model.refreshToday()
        model.checkReminderPermission()
        if (model.dailyWindow) UnlockService.resumeIfEnabled(this)
        model.checkForUpdates()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        model.handleNotification(intent)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Protect recents/screenshots before the first frame and before preferences load.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        if (savedInstanceState == null) model.handleNotification(intent)
        enableEdgeToEdge()
        setContent {
            LaunchedEffect(model.allowScreenshots) {
                if (model.allowScreenshots) window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                else window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            }
            CyclekeepTheme(model.theme) {
                val lightBar = MaterialTheme.colorScheme.surfaceContainer.luminance() > 0.5f
                SideEffect {
                    window.isNavigationBarContrastEnforced = false
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightNavigationBars = lightBar
                        isAppearanceLightStatusBars = lightBar
                    }
                }
                TrackerApp(model)
            }
        }
    }
}
