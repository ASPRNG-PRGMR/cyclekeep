package dev.noobiegg.cyclekeep

import androidx.activity.compose.BackHandler
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.toSize
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties

@Composable
internal fun AboutCyclekeep(version: String, close: () -> Unit, replay: () -> Unit) {
    val links = LocalUriHandler.current
    var fallback by remember { mutableStateOf<String?>(null) }
    fun open(url: String) {
        try {
            links.openUri(url)
        } catch (_: IllegalArgumentException) {
            fallback = url
        }
    }
    AlertDialog(
        onDismissRequest = close,
        properties = DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.widthIn(max = 600.dp).fillMaxWidth(0.94f),
        title = { Text("About Cyclekeep") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    CyclekeepLogo(44.dp)
                    Text("Version $version", style = MaterialTheme.typography.titleMedium)
                }
                Text("I’m Arnab Ranjan Sikdar, the creator of Cyclekeep. I’m genuinely open to suggestions. What would make Cyclekeep more useful to you? I’d love to hear from you on LinkedIn or GitHub.")
                OutlinedButton(onClick = { open("https://github.com/ASPRNG-PRGMR/cyclekeep") }, modifier = Modifier.fillMaxWidth()) {
                    Text("GitHub repository")
                }
                OutlinedButton(onClick = { open("https://www.linkedin.com/in/arnab-ranjan-sikdar/") }, modifier = Modifier.fillMaxWidth()) {
                    Text("Arnab on LinkedIn")
                }
                fallback?.let { url ->
                    androidx.compose.foundation.text.selection.SelectionContainer { Text("Copy this link to open it in a browser\n$url") }
                }
            }
        },
        confirmButton = {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Button(
                    onClick = replay,
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    colors = proceedButtonColors(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                ) { Text("How to use Cyclekeep", maxLines = 1, fontSize = 13.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center) }
                Button(onClick = close, colors = cancelButtonColors()) { Text("Close") }
            }
        },
    )
}

internal enum class TourStep(val heading: String, val hint: String) {
    Day("Pick a day", "Tap a date in Cycles. Swipe sideways to change months."),
    Log("Open your check-in", "Tap Log this day to add details, or Edit this day to revisit a saved entry."),
    Start("Mark the first day", "Turn this on once at the start of each period. You can leave bleeding details blank."),
    Details("Add details", "Open this section to record pain, symptoms or a note. Each is optional."),
    Save("Save your entry", "Save stores your check-in on this device. This practice entry won’t be saved."),
    History("Review your history", "Open History to see the days you’ve logged."),
    Search("Find a past entry", "Search notes or symptoms here. Tap a result to edit it."),
    Care("Open Care", "Manage your pill schedule, appointments and cycle preferences here."),
    Pattern("Set your pattern", "Open Your pattern to adjust your usual period and cycle lengths."),
    Lengths("Adjust your usual lengths", "Use − and + to change the number of days. Replay this tour anytime from Info at the top right."),
}

internal class TourFocus(val step: TourStep) {
    var bounds by mutableStateOf<Rect?>(null)
}

internal val LocalTour = compositionLocalOf<TourFocus?> { null }

@Composable
internal fun Modifier.tourTarget(step: TourStep): Modifier {
    val focus = LocalTour.current ?: return this
    if (focus.step != step) return this
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(focus) {
        withFrameNanos { }
        requester.bringIntoView()
    }
    return bringIntoViewRequester(requester).onGloballyPositioned {
        focus.bounds = Rect(it.positionInRoot(), it.size.toSize())
    }
}

@Composable
internal fun GuidedApp(active: Boolean, reduceMotion: Boolean, finish: () -> Unit, content: @Composable (TourStep?) -> Unit) {
    var page by rememberSaveable(active) { mutableIntStateOf(0) }
    var auto by rememberSaveable(active) { mutableStateOf(false) }
    val focus = remember(active, page) { if (active) TourFocus(TourStep.entries[page]) else null }
    CompositionLocalProvider(LocalTour provides focus) {
        Box(Modifier.fillMaxSize()) {
            key(active) {
                Box(if (active) Modifier.clearAndSetSemantics { hideFromAccessibility() } else Modifier) {
                    content(focus?.step)
                }
            }
            if (focus != null) {
                fun back() {
                    auto = false
                    if (page == 0) finish() else page--
                }
                fun next() {
                    if (page == TourStep.entries.lastIndex) finish() else page++
                }
                LaunchedEffect(focus, auto) {
                    if (focus.step == TourStep.Lengths) auto = false
                    else if (auto) {
                        snapshotFlow { focus.bounds }.first { it != null }
                        delay(5_000)
                        next()
                    }
                }
                BackHandler { back() }
                TourOverlay(focus, reduceMotion, auto, { auto = !auto }, ::back, ::next, finish)
            }
        }
    }
}

@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun TourOverlay(
    focus: TourFocus, reduceMotion: Boolean, auto: Boolean, toggleAuto: () -> Unit,
    back: () -> Unit, next: () -> Unit, finish: () -> Unit,
) {
    // Keep the last complete card and spotlight together while the new target is laid out.
    var lastMeasured by remember { mutableStateOf<TourFocus?>(null) }
    val visible = if (focus.bounds != null) focus else lastMeasured
    SideEffect { lastMeasured = visible }
    val step = visible?.step
    val density = LocalDensity.current
    val target = visible?.bounds?.inflate(with(density) { 5.dp.toPx() })
    val accent = MaterialTheme.colorScheme.primaryContainer
    val pulse = remember(visible) { Animatable(0f) }
    LaunchedEffect(visible, reduceMotion) {
        if (!reduceMotion) pulse.animateTo(1f, repeatable(4, tween(420), RepeatMode.Reverse))
    }
    BoxWithConstraints(Modifier.fillMaxSize().pointerInput(focus) {
        detectTapGestures { tap -> if (focus.bounds?.contains(tap) == true) next() }
    }) {
        val above = target != null && target.center.y > constraints.maxHeight / 2f
        Canvas(Modifier.fillMaxSize()) {
            val shade = Color.Black.copy(alpha = 0.7f)
            if (target == null) {
                drawRect(shade)
                return@Canvas
            }
            val outline = Path().apply { addRoundRect(RoundRect(target, CornerRadius(16.dp.toPx()))) }
            clipPath(outline, ClipOp.Difference) { drawRect(shade) }
            drawPath(outline, Color.White, style = Stroke(2.dp.toPx()))
            val direction = if (above) 1f else -1f
            val edge = if (above) target.top else target.bottom
            val tip = Offset(target.center.x, edge - direction * (7 + 5 * pulse.value).dp.toPx())
            val tail = Offset(tip.x, tip.y - direction * 26.dp.toPx())
            val arrow = Path().apply {
                moveTo(tail.x, tail.y)
                lineTo(tip.x, tip.y)
                moveTo(tip.x - 9.dp.toPx(), tip.y - direction * 10.dp.toPx())
                lineTo(tip.x, tip.y)
                lineTo(tip.x + 9.dp.toPx(), tip.y - direction * 10.dp.toPx())
            }
            drawPath(arrow, Color.Black.copy(alpha = 0.45f), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round))
            drawPath(arrow, Color.White, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        if (target == null || step == null) return@BoxWithConstraints
        val gap = with(density) {
            if (above) (constraints.maxHeight - target.top).toDp() + 44.dp
            else target.bottom.toDp() + 44.dp
        }
        val anchor = if (above) Alignment.BottomCenter else Alignment.TopCenter
        Box(Modifier.fillMaxSize().padding(top = if (above) 0.dp else gap, bottom = if (above) gap else 0.dp)
            .safeDrawingPadding().padding(horizontal = 14.dp), contentAlignment = anchor) {
            Surface(Modifier.widthIn(max = 380.dp).fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite },
                shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface, shadowElevation = 14.dp) {
                Column(Modifier.verticalScroll(key(step) { rememberScrollState() }).padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(shape = RoundedCornerShape(12.dp), color = accent) {
                            Text("${step.ordinal + 1} / ${TourStep.entries.size}", Modifier.padding(8.dp), style = MaterialTheme.typography.labelSmall)
                        }
                        Text(step.heading, Modifier.padding(start = 10.dp), style = MaterialTheme.typography.titleMedium)
                    }
                    Text(step.hint, style = MaterialTheme.typography.bodyMedium)
                    FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End,
                        itemVerticalAlignment = Alignment.CenterVertically) {
                        val compact = PaddingValues(horizontal = 8.dp)
                        TextButton(onClick = finish, contentPadding = compact) { Text("Skip tour") }
                        if (step != TourStep.Day) {
                            TextButton(onClick = back, contentPadding = compact) { Text("Back") }
                        }
                        if (step != TourStep.Lengths) {
                            TextButton(onClick = toggleAuto, contentPadding = compact) {
                                Text(if (auto) "Pause" else "Auto")
                            }
                        }
                        Button(onClick = next, contentPadding = PaddingValues(horizontal = 14.dp)) {
                            Text(if (step == TourStep.Lengths) "Done" else "Next")
                        }
                    }
                }
            }
        }
    }
}
