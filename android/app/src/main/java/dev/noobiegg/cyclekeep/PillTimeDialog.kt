package dev.noobiegg.cyclekeep

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import java.util.Locale
import java.time.LocalTime
import java.time.format.ResolverStyle
import java.time.format.DateTimeFormatter

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

private val amPmFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun PillTimeDialog(
    initial: LocalTime,
    reduceMotion: Boolean,
    dismiss: () -> Unit,
    select: (LocalTime) -> Unit,
) {
    val prefs = LocalContext.current.getSharedPreferences("appearance", 0)
    var use24Hour by rememberSaveable { mutableStateOf(prefs.getBoolean("pillClock24Hour", true)) }
    val clock = rememberTimePickerState(initial.hour, initial.minute, is24Hour = false)
    var typing by rememberSaveable { mutableStateOf(false) }
    var typedTime by rememberSaveable { mutableStateOf(initial.format(timeFormat)) }
    val entryFormat = if (use24Hour) timeFormat.withResolverStyle(ResolverStyle.STRICT) else amPmFormat
    val parsedTime = runCatching {
        LocalTime.parse(typedTime.trim().uppercase(Locale.ENGLISH), entryFormat)
    }.getOrNull()
    val selection = if (typing) parsedTime else LocalTime.of(clock.hour, clock.minute)
    val colors = MaterialTheme.colorScheme

    AlertDialog(
        onDismissRequest = dismiss,
        modifier = Modifier.widthIn(max = 392.dp).fillMaxWidth().padding(horizontal = 8.dp),
        properties = DialogProperties(usePlatformDefaultWidth = false),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Pill time", Modifier.weight(1f))
                TextButton(enabled = selection != null, onClick = {
                    selection?.let {
                        use24Hour = !use24Hour
                        if (typing) typedTime = it.format(if (use24Hour) timeFormat else amPmFormat)
                        prefs.edit().putBoolean("pillClock24Hour", use24Hour).apply()
                    }
                }) { Text(if (use24Hour) "Use 12-hour format" else "Use 24-hour format") }
            }
        },
        text = {
            Crossfade(
                targetState = typing,
                modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                animationSpec = if (reduceMotion) snap() else tween(160),
                label = "time entry mode",
            ) { keyboard ->
                if (keyboard) {
                    OutlinedTextField(
                        value = typedTime,
                        onValueChange = { typedTime = it.take(16) },
                        label = { Text(if (use24Hour) "Time (24-hour HH:mm)" else "Time with AM or PM") },
                        supportingText = { Text(if (use24Hour) "For example, 09:30 or 21:30." else "For example, 9:30 AM or 9:30 PM.") },
                        isError = parsedTime == null && typedTime.length >= 5,
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii, imeAction = ImeAction.Done),
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        val time = LocalTime.of(clock.hour, clock.minute)
                        val readout = time.format(if (use24Hour) timeFormat else amPmFormat)
                        Text(when (time) {
                            LocalTime.MIDNIGHT -> "$readout · Midnight"
                            LocalTime.NOON -> "$readout · Noon"
                            else -> readout
                        }, style = MaterialTheme.typography.headlineMedium)
                        Text("Choose the hour, then the minutes.")
                        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            // Allow room for the dial and AM/PM controls. Keep it visible in narrow windows at high zoom.
                            val density = LocalDensity.current
                            val dialScale = (maxWidth / 328.dp).coerceAtMost(1f)
                            val dialDensity = if (dialScale == 1f) density else
                                Density(density.density * dialScale, density.fontScale)
                            CompositionLocalProvider(LocalDensity provides dialDensity) {
                                TimePicker(
                                    state = clock,
                                    layoutType = TimePickerLayoutType.Vertical,
                                    colors = TimePickerDefaults.colors(
                                        clockDialColor = colors.surfaceContainerLow,
                                        selectorColor = colors.primary,
                                        clockDialSelectedContentColor = colors.onPrimary,
                                        clockDialUnselectedContentColor = colors.onSurface,
                                        timeSelectorSelectedContainerColor = colors.primaryContainer,
                                        timeSelectorSelectedContentColor = colors.onPrimaryContainer,
                                        timeSelectorUnselectedContainerColor = colors.surfaceContainer,
                                        timeSelectorUnselectedContentColor = colors.onSurfaceVariant,
                                    ),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(enabled = selection != null, onClick = { selection?.let(select) }) { Text("Set time") }
        },
        dismissButton = {
            TextButton(onClick = {
                if (typing) {
                    parsedTime?.let {
                        clock.hour = it.hour
                        clock.minute = it.minute
                    }
                } else {
                    typedTime = LocalTime.of(clock.hour, clock.minute).format(entryFormat)
                }
                typing = !typing
            }) { Text(if (typing) "Use clock dial" else "Enter with keyboard") }
            TextButton(onClick = dismiss) { Text("Cancel") }
        },
    )
}
