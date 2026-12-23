package dev.noobiegg.cyclekeep

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.*
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.edit
import java.time.LocalTime
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val inputSize = 272.dp

private fun displayHour(hour: Int, use24Hour: Boolean): String =
    if (use24Hour) twoDigits(hour) else ((hour + 11) % 12 + 1).toString()

@Composable
internal fun CareTimeDialog(
    title: String,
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
    var showCursor by rememberSaveable { mutableStateOf(prefs.getBoolean("pillKeypadCursor", true)) }
    // A label tap replaces the whole field. A digit tap chooses a specific edit position.
    var cursor by rememberSaveable { mutableStateOf<Int?>(null) }
    var hour by rememberSaveable { mutableStateOf(displayHour(initial.hour, use24Hour)) }
    var minute by rememberSaveable { mutableStateOf(twoDigits(initial.minute)) }
    val hourRange = if (use24Hour) 0..23 else 1..12
    val validHour = hour.toIntOrNull()?.takeIf { it in hourRange }
    val validMinute = minute.toIntOrNull()?.takeIf { it in 0..59 }
    val hourOfDay = validHour?.let { if (use24Hour) it else it % 12 + if (pm) 12 else 0 }
    val selection = if (hourOfDay != null && validMinute != null) LocalTime.of(hourOfDay, validMinute) else null

    val shownHour = if ((keypad && editingHour) || hourOfDay == null) hour else displayHour(hourOfDay, use24Hour)
    val shownMinute = if ((keypad && !editingHour) || validMinute == null) minute else twoDigits(validMinute)

    fun selectField(isHour: Boolean, position: Int? = null) {
        if (isHour) hour = shownHour else minute = shownMinute
        editingHour = isHour
        cursor = position
    }

    fun enter(digits: String) {
        val current = if (editingHour) hour else minute
        val at = cursor ?: current.length
        val next = when {
            digits.isEmpty() -> {
                if (at == 0) return
                cursor = at - 1
                current.removeRange(at - 1, at)
            }
            cursor == null || digits == "00" -> {
                cursor = digits.length
                digits
            }
            at < 2 -> {
                cursor = at + 1
                // Insert into a partial field or overwrite the digit to the right in a full one.
                current.replaceRange(at, if (current.length == 2) at + 1 else at, digits)
            }
            else -> return
        }
        if (editingHour) {
            hour = next
            if (cursor == 2 && next.toInt() in hourRange) selectField(false)
        } else minute = next
    }

    val focus = remember { FocusRequester() }
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        LaunchedEffect(keypad) { if (keypad) focus.requestFocus() }
        Surface(
            modifier = Modifier.widthIn(max = 328.dp).fillMaxWidth().padding(12.dp)
                .onPreviewKeyEvent { event ->
                    if (!keypad || event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                    val digit = event.utf16CodePoint.toChar()
                    when {
                        digit in '0'..'9' -> enter(digit.toString())
                        event.key == Key.Backspace -> enter("")
                        event.key == Key.DirectionLeft || event.key == Key.DirectionRight -> {
                            val length = if (editingHour) hour.length else minute.length
                            val step = if (event.key == Key.DirectionLeft) -1 else 1
                            cursor = ((cursor ?: length) + step).coerceIn(0, length)
                        }
                        else -> return@onPreviewKeyEvent false
                    }
                    true
                }.focusRequester(focus).focusable(enabled = keypad),
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
        ) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 12.dp, vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp),
            ) {
                ClockRow {
                    Text(title, style = MaterialTheme.typography.titleLarge)
                    TextButton(contentPadding = PaddingValues(horizontal = 4.dp), enabled = selection != null, onClick = {
                        selection?.let {
                            pm = it.hour >= 12
                            use24Hour = !use24Hour
                            hour = displayHour(it.hour, use24Hour)
                            cursor = null
                            prefs.edit { putBoolean("pillClock24Hour", use24Hour) }
                        }
                    }) { Text(if (use24Hour) "Use 12-hour format" else "Use 24-hour format", style = MaterialTheme.typography.labelMedium) }
                }
                Row(Modifier.fillMaxWidth().heightIn(min = 52.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        when {
                            validHour == null -> if (use24Hour) "Enter an hour from 00 to 23." else "Enter an hour from 1 to 12."
                            validMinute == null -> "Enter minutes from 00 to 59."
                            else -> "Tap Hour or Minute to edit."
                        },
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (selection == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (keypad) Row(
                        Modifier.heightIn(min = 48.dp).toggleable(showCursor, role = Role.Checkbox) {
                            showCursor = it
                            cursor = null
                            prefs.edit { putBoolean("pillKeypadCursor", it) }
                        },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(checked = showCursor, onCheckedChange = null)
                        Text("Keypad cursor", Modifier.padding(start = 6.dp), style = MaterialTheme.typography.labelMedium)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().selectableGroup(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val caret = if (keypad && showCursor) cursor ?: (if (editingHour) hour else minute).length else null
                    ClockField(
                        "Hour", shownHour, editingHour, validHour == null, Modifier.weight(1f),
                        keypad && showCursor, caret, reduceMotion,
                    ) { selectField(true, it) }
                    Text(":", Modifier.padding(top = 20.dp), style = MaterialTheme.typography.displaySmall)
                    ClockField(
                        "Minute", shownMinute, !editingHour, validMinute == null, Modifier.weight(1f),
                        keypad && showCursor, caret, reduceMotion,
                    ) { selectField(false, it) }
                }
                ClockRow {
                    Text(selection?.let(::timeOfDay).orEmpty(), style = MaterialTheme.typography.titleLarge)
                    PeriodSwitch(if (use24Hour) hourOfDay?.let { it >= 12 } else pm, reduceMotion) { afternoon ->
                        pm = afternoon
                        if (use24Hour && hourOfDay != null) {
                            hour = twoDigits(hourOfDay % 12 + if (afternoon) 12 else 0)
                            if (editingHour) cursor = null
                        }
                    }
                }
                Crossfade(
                    targetState = keypad,
                    modifier = Modifier.fillMaxWidth().height(inputSize),
                    animationSpec = tween(if (reduceMotion) 0 else 160),
                    label = "Time input",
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
                    TextButton(contentPadding = PaddingValues(horizontal = 4.dp), enabled = selection != null, onClick = {
                        selectField(editingHour)
                        keypad = !keypad
                    }) { Text(if (keypad) "Use dial" else "Use keypad") }
                    TextButton(contentPadding = PaddingValues(horizontal = 4.dp), onClick = dismiss) { Text("Cancel") }
                    Button(contentPadding = PaddingValues(horizontal = 12.dp), modifier = Modifier.heightIn(min = 48.dp), enabled = selection != null, onClick = { selection?.let(select) }) { Text("Set time") }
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
    keypad: Boolean,
    caret: Int?,
    reduceMotion: Boolean,
    onSelect: (Int?) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val outline = when {
        invalid -> colors.error
        selected -> colors.primary
        else -> colors.outlineVariant
    }
    Surface(
        selected = selected,
        onClick = { onSelect(null) },
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = if (selected) colors.surface else colors.surfaceContainerLow,
        border = BorderStroke(if (selected) 2.dp else 1.dp, outline),
    ) {
        Column(Modifier.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = if (selected || invalid) outline else colors.onSurfaceVariant)
            ClockDigits(value, invalid, if (selected) caret else null, reduceMotion, if (keypad) onSelect else null)
        }
    }
}

@Composable
private fun ClockDigits(
    value: String,
    invalid: Boolean,
    caret: Int?,
    reduceMotion: Boolean,
    position: ((Int) -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(value, caret, reduceMotion) {
        visible = true
        if (caret != null && !reduceMotion) {
            while (true) {
                delay(500)
                visible = !visible
            }
        }
    }
    val move by rememberUpdatedState(position)
    fun place(point: Offset) {
        layout?.let { move?.invoke(it.getOffsetForPosition(point).coerceIn(0, value.length)) }
    }
    val touch = if (position == null) Modifier else Modifier
        .pointerInput(value) { detectTapGestures { place(it) } }
        .pointerInput(value) {
            detectHorizontalDragGestures(onDragStart = { place(it) }) { change, _ -> place(change.position) }
        }
    Text(
        value.ifEmpty { "–" },
        modifier = Modifier.fillMaxWidth().then(touch).drawWithContent {
            drawContent()
            val text = layout
            if (caret != null && visible && text != null) {
                val x = text.getCursorRect(caret.coerceAtMost(text.layoutInput.text.length)).left
                drawLine(colors.primary, Offset(x, size.height * 0.1f), Offset(x, size.height * 0.9f), 2.dp.toPx())
            }
        },
        onTextLayout = { layout = it },
        textAlign = TextAlign.Center,
        style = MaterialTheme.typography.displaySmall,
        color = if (invalid) colors.error else colors.onSurface,
    )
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
                        Text(digits.ifEmpty { "⌫" }, style = MaterialTheme.typography.headlineMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodSwitch(pm: Boolean?, reduceMotion: Boolean, onChange: (Boolean) -> Unit) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val position by animateFloatAsState(
        if (pm == true) 1f else 0f,
        if (reduceMotion || pm == null) snap() else tween(250),
        label = "AM/PM selection",
    )
    val change by rememberUpdatedState(onChange)
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.selectableGroup().background(colors.surfaceContainerLow, CircleShape).padding(4.dp)
            .drawBehind {
                if (pm == null) return@drawBehind
                val t = if (rtl) 1f - position else position
                val squash = 4f * t * (1f - t)
                val half = size.width / 2
                val width = half * (1f + 0.18f * squash)
                val height = size.height * (1f - 0.12f * squash)
                drawRoundRect(colors.primary,
                    Offset(half * t + (half - width) / 2, (size.height - height) / 2),
                    Size(width, height), CornerRadius(height / 2))
            }
            .pointerInput(pm != null, rtl) {
                if (pm == null) return@pointerInput
                var distance = 0f
                detectHorizontalDragGestures(
                    onDragStart = { distance = 0f },
                    onHorizontalDrag = { _, delta -> distance += delta },
                    onDragEnd = { if (distance != 0f) change((distance > 0f) != rtl) },
                )
            },
    ) {
        listOf("AM", "PM").forEachIndexed { index, label ->
            val afternoon = index == 1
            val selected = pm == afternoon
            Box(
                Modifier
                    .selectable(selected, enabled = pm != null, role = Role.RadioButton) { onChange(afternoon) }
                    .sizeIn(minWidth = 68.dp, minHeight = 48.dp).padding(horizontal = 8.dp),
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
        Modifier.widthIn(max = inputSize).fillMaxWidth().aspectRatio(1f)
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
                Text(label, style = MaterialTheme.typography.titleLarge, color = if (option == value) colors.onPrimary else colors.onSurface)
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
