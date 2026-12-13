package dev.noobiegg.cyclekeep

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val timeFormat = DateTimeFormatter.ofPattern("HH:mm")

private val amPmFormat = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT)

@Composable
internal fun PillTimeDialog(
    initial: LocalTime,
    reduceMotion: Boolean,
    dismiss: () -> Unit,
    select: (LocalTime) -> Unit,
) {
    val prefs = LocalContext.current.getSharedPreferences("appearance", 0)
    var use24Hour by rememberSaveable { mutableStateOf(prefs.getBoolean("pillClock24Hour", true)) }
    var hour by rememberSaveable { mutableIntStateOf(initial.hour) }
    var minute by rememberSaveable { mutableIntStateOf(initial.minute) }
    var editingHour by rememberSaveable { mutableStateOf(true) }
    var typing by rememberSaveable { mutableStateOf(false) }
    var typedTime by rememberSaveable { mutableStateOf(initial.format(timeFormat)) }
    val entryFormat = if (use24Hour) timeFormat.withResolverStyle(ResolverStyle.STRICT) else amPmFormat
    val parsedTime = runCatching {
        LocalTime.parse(typedTime.trim().uppercase(Locale.ENGLISH), entryFormat)
    }.getOrNull()
    val dialTime = LocalTime.of(hour, minute)
    val selection = if (typing) parsedTime else dialTime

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
                    PillClock(
                        time = dialTime,
                        use24Hour = use24Hour,
                        editingHour = editingHour,
                        selectField = { editingHour = it },
                        setAfternoon = { hour = hour % 12 + if (it) 12 else 0 },
                        selectDialValue = {
                            if (editingHour) hour = hour / 12 * 12 + it else minute = it
                        },
                    )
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
                        hour = it.hour
                        minute = it.minute
                    }
                } else {
                    typedTime = dialTime.format(entryFormat)
                }
                typing = !typing
            }) { Text(if (typing) "Use clock dial" else "Enter with keyboard") }
            TextButton(onClick = dismiss) { Text("Cancel") }
        },
    )
}

@Composable
private fun PillClock(
    time: LocalTime,
    use24Hour: Boolean,
    editingHour: Boolean,
    selectField: (Boolean) -> Unit,
    setAfternoon: (Boolean) -> Unit,
    selectDialValue: (Int) -> Unit,
) {
    val hourOnDial = time.hour % 12
    val shownHour = when {
        use24Hour -> twoDigits(time.hour)
        hourOnDial == 0 -> "12"
        else -> hourOnDial.toString()
    }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text("Tap Hour or Minute to edit.", style = MaterialTheme.typography.bodyMedium)
        Row(
            modifier = Modifier.fillMaxWidth().selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ClockChoice("Hour", editingHour, Modifier.weight(1f), shownHour) { selectField(true) }
            Text(":", style = MaterialTheme.typography.headlineMedium)
            ClockChoice("Minute", !editingHour, Modifier.weight(1f), twoDigits(time.minute)) { selectField(false) }
        }
        Text(timeOfDay(time), style = MaterialTheme.typography.titleMedium)
        Row(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val periodButton = Modifier.widthIn(min = 68.dp).heightIn(min = 48.dp)
            ClockChoice("AM", time.hour < 12, periodButton) { setAfternoon(false) }
            ClockChoice("PM", time.hour >= 12, periodButton) { setAfternoon(true) }
        }
        ClockDial(editingHour, if (editingHour) hourOnDial else time.minute, selectDialValue)
    }
}

@Composable
private fun ClockChoice(
    label: String,
    selected: Boolean,
    modifier: Modifier,
    value: String? = null,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = if (selected) colors.primaryContainer else colors.surfaceContainer,
        contentColor = if (selected) colors.onPrimaryContainer else colors.onSurface,
        border = BorderStroke(1.dp, if (selected) colors.primary else colors.outline),
    ) {
        Column(
            Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(label, style = if (value == null) MaterialTheme.typography.labelLarge else MaterialTheme.typography.labelMedium)
            if (value != null) Text(value, style = MaterialTheme.typography.headlineMedium)
        }
    }
}

private fun twoDigits(value: Int): String = value.toString().padStart(2, '0')

private fun timeOfDay(time: LocalTime): String = when {
    time == LocalTime.MIDNIGHT -> "Midnight"
    time == LocalTime.NOON -> "Noon"
    time.hour < 5 -> "Night"
    time.hour < 12 -> "Morning"
    time.hour < 17 -> "Afternoon"
    time.hour < 21 -> "Evening"
    else -> "Night"
}

@Composable
private fun ClockDial(editingHour: Boolean, value: Int, select: (Int) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val steps = if (editingHour) 12 else 60
    val latestSelect by rememberUpdatedState(select)
    BoxWithConstraints(
        Modifier.widthIn(max = 256.dp).fillMaxWidth().aspectRatio(1f)
            .background(colors.surfaceContainerLow, CircleShape)
            .selectableGroup()
            .pointerInput(steps) {
                detectTapGestures { position ->
                    latestSelect(dialValue(position - Offset(size.width / 2f, size.height / 2f), steps))
                }
            }
            .pointerInput(steps) {
                detectDragGestures { change, _ ->
                    latestSelect(dialValue(change.position - Offset(size.width / 2f, size.height / 2f), steps))
                }
            },
    ) {
        val labelSize = maxWidth * 0.18f
        val dialRadius = maxWidth * 0.38f
        Canvas(Modifier.matchParentSize()) {
            val tip = center + dialDirection(value, steps) * dialRadius.toPx()
            drawLine(colors.primary, center, tip, strokeWidth = 2.dp.toPx())
            drawCircle(colors.primary, radius = 4.dp.toPx(), center = center)
            val tipRadius = if (editingHour || value % 5 == 0) labelSize.toPx() / 2 else 5.dp.toPx()
            drawCircle(colors.primary, radius = tipRadius, center = tip)
        }
        repeat(12) { position ->
            val option = if (editingHour) position else position * 5
            val label = if (editingHour) (if (option == 0) 12 else option).toString() else twoDigits(option)
            val direction = dialDirection(option, steps)
            val labelCenter = (maxWidth - labelSize) / 2
            Box(
                Modifier.absoluteOffset(x = labelCenter + dialRadius * direction.x, y = labelCenter + dialRadius * direction.y)
                    .size(labelSize)
                    .selectable(selected = option == value, role = Role.RadioButton, onClick = { select(option) })
                    .semantics {
                        contentDescription = if (editingHour) "$label o'clock" else "$option minutes"
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(label, color = if (option == value) colors.onPrimary else colors.onSurface)
            }
        }
    }
}

private fun dialDirection(value: Int, steps: Int): Offset {
    val angle = value * 2 * PI / steps
    return Offset(sin(angle).toFloat(), -cos(angle).toFloat())
}

private fun dialValue(offset: Offset, steps: Int): Int {
    val angle = atan2(offset.x, -offset.y)
    return (angle * steps / (2 * PI)).roundToInt().mod(steps)
}
