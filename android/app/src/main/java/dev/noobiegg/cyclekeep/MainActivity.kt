package dev.noobiegg.cyclekeep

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
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {
    private val model: TrackerViewModel by viewModels()

    override fun onResume() {
        super.onResume()
        model.checkForUpdates()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Protect recents/screenshots before the first frame and before preferences load.
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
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
                    WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = lightBar
                }
                TrackerApp(model)
            }
        }
    }
}
