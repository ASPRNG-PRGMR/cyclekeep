package dev.noobiegg.cyclekeep

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.edit
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private fun displayHour(hour: Int, use24Hour: Boolean): String =
    if (use24Hour) twoDigits(hour) else ((hour + 11) % 12 + 1).toString()

@Composable
internal fun PillTimeDialog(
    initial: LocalTime,
    reduceMotion: Boolean,
    dismiss: () -> Unit,
    select: (LocalTime) -> Unit,
) {
    val prefs = LocalContext.current.getSharedPreferences("appearance", 0)
    var use24Hour by rememberSaveable { mutableStateOf(prefs.getBoolean("pillClock24Hour", true)) }
    var pm by rememberSaveable { mutableStateOf(initial.hour >= 12) }
    var editingHour by rememberSaveable { mutableStateOf(true) }
    var keypad by rememberSaveable { mutableStateOf(false) }
    var replace by rememberSaveable { mutableStateOf(true) }
    var hour by rememberSaveable { mutableStateOf(displayHour(initial.hour, use24Hour)) }
    var minute by rememberSaveable { mutableStateOf(twoDigits(initial.minute)) }
    val hourRange = if (use24Hour) 0..23 else 1..12
    val validHour = hour.toIntOrNull()?.takeIf { it in hourRange }
    val validMinute = minute.toIntOrNull()?.takeIf { it in 0..59 }
    val hourOfDay = validHour?.let { if (use24Hour) it else it % 12 + if (pm) 12 else 0 }
    val selection = if (hourOfDay != null && validMinute != null) LocalTime.of(hourOfDay, validMinute) else null

    fun selectField(isHour: Boolean) {
        editingHour = isHour
        replace = true
    }

    fun enter(digits: String) {
        val current = if (editingHour) hour else minute
        val next = when {
            digits.isEmpty() -> current.dropLast(1)
            replace || digits == "00" -> digits
            current.length + digits.length <= 2 -> current + digits
            else -> return
        }
        replace = false
        if (editingHour) {
            hour = next
            if (next.length == 2 && next.toInt() in hourRange) selectField(false)
        } else minute = next
    }

    val focus = remember { FocusRequester() }
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LaunchedEffect(keypad) { if (keypad) focus.requestFocus() }
        Surface(
            modifier = Modifier.widthIn(max = 444.dp).fillMaxWidth().padding(12.dp)
                .onPreviewKeyEvent { event ->
                    if (!keypad || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val digit = event.utf16CodePoint.toChar()
                    when {
                        digit in '0'..'9' -> enter(digit.toString())
                        event.key == Key.Backspace -> enter("")
                        else -> return@onPreviewKeyEvent false
                    }
                    true
                }.focusRequester(focus).focusable(enabled = keypad),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                ClockRow {
                    Text("Pill time", style = MaterialTheme.typography.headlineSmall)
                    TextButton(enabled = selection != null, onClick = {
                        selection?.let {
                            pm = it.hour >= 12
                            use24Hour = !use24Hour
                            hour = displayHour(it.hour, use24Hour)
                            replace = true
                            prefs.edit { putBoolean("pillClock24Hour", use24Hour) }
                        }
                    }) { Text(if (use24Hour) "Use 12-hour format" else "Use 24-hour format") }
                }
                Text(
                    when {
                        validHour == null -> if (use24Hour) "Enter an hour from 00 to 23." else "Enter an hour from 1 to 12."
                        validMinute == null -> "Enter minutes from 00 to 59."
                        else -> "Tap Hour or Minute to edit."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (selection == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth().selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val shownHour = if (hourOfDay == null) hour else displayHour(hourOfDay, use24Hour)
                    ClockField("Hour", shownHour, editingHour, validHour == null, Modifier.weight(1f)) { selectField(true) }
                    Text(":", Modifier.padding(top = 20.dp), style = MaterialTheme.typography.displaySmall)
                    ClockField("Minute", validMinute?.let(::twoDigits) ?: minute, !editingHour, validMinute == null, Modifier.weight(1f)) {
                        selectField(false)
                    }
                }
                ClockRow {
                    Text(selection?.let(::timeOfDay).orEmpty(), style = MaterialTheme.typography.titleLarge)
                    PeriodSwitch(if (use24Hour) hourOfDay?.let { it >= 12 } else pm) { afternoon ->
                        pm = afternoon
                        if (use24Hour && hourOfDay != null) {
                            hour = twoDigits(hourOfDay % 12 + if (afternoon) 12 else 0)
                            if (editingHour) replace = true
                        }
                    }
                }
                Crossfade(
                    targetState = keypad,
                    modifier = Modifier.fillMaxWidth().height(256.dp),
                    animationSpec = tween(if (reduceMotion) 0 else 160),
                    label = "Pill time input",
                ) { showKeys ->
                    if (showKeys) {
                        TimeKeypad(::enter)
                    } else if (selection != null) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            ClockDial(editingHour, if (editingHour) selection.hour % 12 else selection.minute) {
                                if (editingHour) hour = displayHour(selection.hour / 12 * 12 + it, use24Hour)
                                else minute = twoDigits(it)
                            }
                        }
                    }
                }
                ClockRow {
                    TextButton(enabled = selection != null, onClick = {
                        keypad = !keypad
                        replace = true
                    }) { Text(if (keypad) "Use dial" else "Use keypad") }
                    TextButton(onClick = dismiss) { Text("Cancel") }
                    Button(enabled = selection != null, onClick = { selection?.let(select) }) { Text("Set time") }
                }
            }
        }
    }
}

@Composable
private fun ClockRow(content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        itemVerticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
private fun ClockField(
    label: String,
    value: String,
    selected: Boolean,
    invalid: Boolean,
    modifier: Modifier,
    onSelect: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val outline = when {
        invalid -> colors.error
        selected -> colors.primary
        else -> colors.outlineVariant
    }
    Surface(
        selected = selected,
        onClick = onSelect,
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = if (selected) colors.surface else colors.surfaceContainerLow,
        border = BorderStroke(if (selected) 2.dp else 1.dp, outline),
    ) {
        Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected || invalid) outline else colors.onSurfaceVariant)
            Text(value.ifEmpty { "–" }, style = MaterialTheme.typography.displayMedium, color = if (invalid) colors.error else colors.onSurface)
        }
    }
}

@Composable
private fun TimeKeypad(enter: (String) -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "00", "0", "")
        keys.chunked(3).forEach { row ->
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { digits ->
                    val number = digits.length == 1
                    val modifier = Modifier.weight(1f).fillMaxHeight()
                    FilledTonalButton(
                        onClick = { enter(digits) },
                        modifier = if (digits.isEmpty()) modifier.semantics { contentDescription = "Backspace" } else modifier,
                        shape = MaterialTheme.shapes.large,
                        contentPadding = PaddingValues(0.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (number) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primary,
                            contentColor = if (number) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onPrimary,
                        ),
                    ) {
                        Text(digits.ifEmpty { "⌫" }, style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodSwitch(pm: Boolean?, onChange: (Boolean) -> Unit) {
    val change by rememberUpdatedState(onChange)
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.selectableGroup().background(colors.surfaceContainerLow, CircleShape).padding(4.dp)
            .pointerInput(pm != null) {
                if (pm == null) return@pointerInput
                var distance = 0f
                detectHorizontalDragGestures(
                    onDragStart = { distance = 0f },
                    onHorizontalDrag = { _, delta -> distance += delta },
                    onDragEnd = { if (distance != 0f) change(distance > 0f) },
                )
            },
    ) {
        listOf("AM", "PM").forEachIndexed { index, label ->
            val afternoon = index == 1
            val selected = pm == afternoon
            Box(
                Modifier.background(if (selected) colors.primary else colors.surfaceContainerLow, CircleShape)
                    .selectable(selected, enabled = pm != null, role = Role.RadioButton) { onChange(afternoon) }
                    .sizeIn(minWidth = 76.dp, minHeight = 48.dp).padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(label, style = MaterialTheme.typography.titleMedium, color = if (selected) colors.onPrimary else colors.onSurface)
            }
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
