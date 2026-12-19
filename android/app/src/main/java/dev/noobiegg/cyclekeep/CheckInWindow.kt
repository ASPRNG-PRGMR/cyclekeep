package dev.noobiegg.cyclekeep

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/** A secure, bounded window on the unlocked default display. It never receives keyboard input. */
internal class CheckInWindow(private val context: Context) : SavedStateRegistryOwner {
    override val lifecycle = LifecycleRegistry(this)
    private val controller = SavedStateRegistryController.create(this)
    override val savedStateRegistry get() = controller.savedStateRegistry
    private var content: ComposeView? = null

    fun show(today: LocalDate, forecast: PeriodForecast, test: Boolean, dismiss: () -> Unit): Boolean {
        val type = WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        return try {
            val display = context.getSystemService(DisplayManager::class.java).getDisplay(Display.DEFAULT_DISPLAY)
                ?: return false
            val host = if (Build.VERSION.SDK_INT >= 30) {
                context.createDisplayContext(display).createWindowContext(type, null)
            } else context
            val manager = host.getSystemService(WindowManager::class.java)
            controller.performRestore(null)
            lifecycle.currentState = Lifecycle.State.CREATED
            val theme = context.getSharedPreferences("appearance", Context.MODE_PRIVATE).getString("theme", "System")
            val view = ComposeView(host)
            content = view
            view.setViewTreeLifecycleOwner(this)
            view.setViewTreeSavedStateRegistryOwner(this)
            view.setContent {
                CyclekeepTheme(theme ?: "System") {
                    DailyCard(today, forecast, dismiss, test = test, open = {
                        val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        runCatching { context.startActivity(intent) }
                        dismiss()
                    })
                }
            }
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT, type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_SECURE or
                    WindowManager.LayoutParams.FLAG_DIM_BEHIND, PixelFormat.TRANSLUCENT
            ).apply {
                gravity = Gravity.CENTER
                dimAmount = 0.35f
            }
            manager.addView(view, params)
            lifecycle.currentState = Lifecycle.State.RESUMED
            true
        } catch (_: RuntimeException) {
            close()
            false
        }
    }

    fun close() {
        content?.let { view ->
            if (view.parent != null) runCatching { view.context.getSystemService(WindowManager::class.java).removeViewImmediate(view) }
            view.disposeComposition()
        }
        content = null
        if (lifecycle.currentState != Lifecycle.State.INITIALIZED) lifecycle.currentState = Lifecycle.State.DESTROYED
    }
}

@Composable
internal fun DailyCard(today: LocalDate, forecast: PeriodForecast, dismiss: () -> Unit, open: () -> Unit, test: Boolean = false) {
    val estimate = forecast.nextStart
    val remaining = estimate?.toEpochDay()?.minus(today.toEpochDay())
    val title = when {
        remaining == null -> "How are you today?"
        remaining < 0 -> "Has your period started?"
        remaining == 0L -> "Your period may start today"
        remaining == 1L -> "Your period may start tomorrow"
        else -> "About $remaining days to go"
    }
    val date = estimate?.format(DateTimeFormatter.ofPattern("d MMMM yyyy"))
    val body = when {
        estimate == null -> "You’ve logged ${forecast.completed} of 4 completed cycles. Log each period start to build your estimate."
        estimate < today -> "Your estimate was $date. Log your first day when it happens."
        else -> "Your next period is estimated around $date. Timing can vary."
    }
    Surface(Modifier.padding(16.dp).widthIn(max = 360.dp).fillMaxWidth(), shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 8.dp) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(painterResource(R.drawable.ic_reminder), null, Modifier.size(32.dp), tint = MaterialTheme.colorScheme.primary)
                Text(if (test) "Cyclekeep · Test" else "Cyclekeep", style = MaterialTheme.typography.titleMedium)
            }
            Text(today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")),
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
            Text(title, style = MaterialTheme.typography.headlineMedium, fontFamily = FontFamily.Serif)
            Text(body, style = MaterialTheme.typography.bodyMedium)
            Button(onClick = open, modifier = Modifier.fillMaxWidth()) { Text("Open Cyclekeep") }
            TextButton(onClick = dismiss, modifier = Modifier.fillMaxWidth()) { Text(if (test) "Dismiss test" else "Dismiss for today") }
        }
    }
}
