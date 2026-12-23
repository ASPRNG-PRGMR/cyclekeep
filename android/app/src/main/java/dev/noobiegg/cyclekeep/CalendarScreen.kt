package dev.noobiegg.cyclekeep

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val monthFormat = DateTimeFormatter.ofPattern("MMMM yyyy")
private val calendarDateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy")
private val firstMonth = YearMonth.of(1900, 1)
private const val monthCount = (9999 - 1900 + 1) * 12
private fun monthIndex(month: YearMonth) = (month.year - 1900) * 12 + month.monthValue - 1

private fun YearMonth.weekRows() = (atDay(1).dayOfWeek.value - 1 + lengthOfMonth() + 6) / 7

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun CalendarScreen(
    model: TrackerViewModel,
    selected: LocalDate,
    select: (LocalDate) -> Unit,
    edit: () -> Unit,
    care: () -> Unit,
) {
    val entries = model.entries
    val today = model.today
    val reduceMotion = model.reduceMotion
    val cellHeight = (46 * LocalDensity.current.fontScale.coerceAtLeast(1f)).dp
    val byDate = remember(entries) { entries.associateBy { it.date } }
    val entry = byDate[selected]
    val timeline = remember(entries) { PhaseTimeline(entries) }
    val pager = rememberPagerState(initialPage = monthIndex(YearMonth.from(selected)), pageCount = { monthCount })
    val scope = rememberCoroutineScope()
    val month = firstMonth.plusMonths(pager.currentPage.toLong())
    var menu by remember { mutableStateOf(false) }
    var jumpYear by remember { mutableStateOf(month.year.toString()) }
    fun navigate(target: YearMonth, date: LocalDate = target.atDay(1)) {
        select(date)
        scope.launch {
            if (reduceMotion) pager.scrollToPage(monthIndex(target))
            else pager.animateScrollToPage(monthIndex(target))
        }
    }
    fun returnToday() { navigate(YearMonth.from(today), today) }
    LaunchedEffect(pager.settledPage) {
        val settledMonth = firstMonth.plusMonths(pager.settledPage.toLong())
        if (YearMonth.from(selected) != settledMonth) select(settledMonth.atDay(1))
    }
    val rows = month.weekRows()
    val gridHeight by animateDpAsState(cellHeight * rows, if (reduceMotion) snap() else tween(220), label = "month height")
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(horizontal = 10.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    TextButton(onClick = { jumpYear = month.year.toString(); menu = true }, modifier = Modifier.testTag("month-picker")) {
                        Text("${month.format(monthFormat)} ▾", style = MaterialTheme.typography.titleLarge)
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, modifier = Modifier.heightIn(max = 420.dp)) {
                        Row(Modifier.width(280.dp).padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                            TextButton(onClick = { jumpYear = ((jumpYear.toIntOrNull() ?: month.year) - 1).coerceAtLeast(1900).toString() }) { Text("−") }
                            OutlinedTextField(jumpYear, onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) jumpYear = it },
                                label = { Text("Year") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
                            TextButton(onClick = { jumpYear = ((jumpYear.toIntOrNull() ?: month.year) + 1).coerceAtMost(9999).toString() }) { Text("+") }
                        }
                        (1..12).forEach { number ->
                            val year = jumpYear.toIntOrNull()
                            DropdownMenuItem(text = { Text(java.time.Month.of(number).getDisplayName(java.time.format.TextStyle.FULL, java.util.Locale.getDefault())) },
                                enabled = year != null && year in 1900..9999,
                                onClick = { if (year != null) { menu = false; navigate(YearMonth.of(year, number)) } })
                        }
                    }
                }
                IconButton(onClick = { navigate(month.minusMonths(1)) }, enabled = pager.currentPage > 0) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month")
                }
                IconButton(onClick = { navigate(month.plusMonths(1)) }, enabled = pager.currentPage < monthCount - 1) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month")
                }
            }
            Row(Modifier.fillMaxWidth()) {
                listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach {
                    Text(it.take(1), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
                }
            }
            HorizontalPager(state = pager, modifier = Modifier.fillMaxWidth().height(gridHeight).testTag("month-pager"),
                key = { it }) { index ->
                val pageMonth = firstMonth.plusMonths(index.toLong())
                val offset = pageMonth.atDay(1).dayOfWeek.value - 1
                Column(Modifier.fillMaxSize().graphicsLayer {
                    if (!reduceMotion) {
                        val distance = kotlin.math.abs(pager.currentPage - index + pager.currentPageOffsetFraction)
                        scaleX = 1f - 0.06f * distance.coerceIn(0f, 1f)
                    }
                }) {
                    repeat(pageMonth.weekRows()) { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            repeat(7) { column ->
                                val day = row * 7 + column - offset + 1
                                if (day !in 1..pageMonth.lengthOfMonth()) Spacer(Modifier.weight(1f).height(cellHeight))
                                else {
                                    val date = pageMonth.atDay(day)
                                    CalendarDay(
                                        date, today, selected, byDate[date], entries, timeline, model.periodDays,
                                        select, ::returnToday, Modifier.weight(1f).height(cellHeight),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider(Modifier.padding(horizontal = 8.dp))
            FlowRow(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(horizontal = 6.dp), horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.Center, itemVerticalAlignment = Alignment.CenterVertically) {
                Text(selected.format(calendarDateFormat), style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.combinedClickable(onClick = {}, onDoubleClick = { returnToday() })
                        .semantics { contentDescription = "Selected date. Double tap to return to today" })
                if (selected != today) TextButton(onClick = { returnToday() }) { Text("Today") }
            }
            Button(onClick = edit, enabled = !model.busy && !pager.isScrollInProgress && (model.developerMode || selected <= today),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp).heightIn(min = 50.dp).tourTarget(TourStep.Log)) {
                Text(if (entry != null) "Edit this day" else "Log this day")
            }
            val phase = timeline.phaseOn(selected, today)
            val details = listOfNotNull(
                phase?.let { if (entry?.phase == null && entry?.periodStart != true) "${it.display} · carried forward" else it.display },
                entry?.flow?.takeUnless { it == Flow.UNKNOWN }?.label,
                if (entry?.periodStart == true) "Period started" else null,
                entry?.pain?.let { "Pain $it/10" },
                entry?.symptoms?.takeIf { it.isNotEmpty() }?.joinToString(", "),
                entry?.note?.takeIf(String::isNotBlank),
            )
            if (details.isNotEmpty()) Text(details.joinToString(" · "), Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
        }
    }
    DayCareSummary(model, selected, care)
    var showKey by rememberSaveable { mutableStateOf(false) }
    Column {
        TextButton(onClick = { showKey = !showKey }) {
            Text(if (showKey) "Hide calendar key ▴" else "Calendar key ▾")
        }
        if (showKey) Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("🩸 Bleeding   · Spotting   ○ No bleeding   • Entry", style = MaterialTheme.typography.bodySmall)
            Text("◇ Expected period · not logged", style = MaterialTheme.typography.bodySmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                CyclePhase.entries.forEach { Text(it.display, style = MaterialTheme.typography.bodySmall) }
            }
            Text("A phase carries forward until the next change or period start. Bleeding is logged separately.",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            Text("Swipe sideways to change month. Double-tap a day to return to today.", style = MaterialTheme.typography.bodySmall)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CalendarDay(
    date: LocalDate,
    today: LocalDate,
    selected: LocalDate,
    record: DayEntry?,
    entries: List<DayEntry>,
    timeline: PhaseTimeline,
    periodDays: Int,
    select: (LocalDate) -> Unit,
    returnToday: () -> Unit,
    modifier: Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val phase = timeline.phaseOn(date, today)
    val expected = remember(entries, date, periodDays) {
        CyclePattern.expected(entries, date, periodDays)
    }
    val marker = phase?.symbol ?: record?.flow?.symbol?.takeIf(String::isNotEmpty)
        ?: if (expected) "◇" else if (record != null) "•" else ""
    val description = listOfNotNull(date.format(calendarDateFormat),
        record?.flow?.label ?: if (expected) "expected period, not logged" else "not logged",
        phase?.label).joinToString(", ")
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier.padding(vertical = 2.dp).then(if (date == selected) Modifier.tourTarget(TourStep.Day) else Modifier).clip(shape)
            .combinedClickable(onClick = { select(date) }, onDoubleClick = returnToday)
            .semantics { contentDescription = description; this.selected = date == selected },
        shape = shape,
        border = if (date == today && date != selected) BorderStroke(1.dp, colors.primary) else null,
        color = when {
            date == selected -> colors.primary
            record?.flow?.isPeriod == true -> colors.primaryContainer
            else -> colors.surface
        },
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Text(date.dayOfMonth.toString(), style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (date == selected || date == today) FontWeight.Bold else FontWeight.Normal)
            if (entries.isNotEmpty()) Text(marker.ifEmpty { " " }, fontSize = 15.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun DayCareSummary(model: TrackerViewModel, date: LocalDate, open: () -> Unit) {
    val due = model.care.plans.filter { it.due(date) }
    val visits = model.care.appointments.filter { it.date == date }.sortedBy { it.time }
    val doseLogs = model.care.doses.filter { it.date == date }.associateBy { it.planId }
    Surface(onClick = open, shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Pills & plans", style = MaterialTheme.typography.titleMedium)
                if (due.isEmpty() && visits.isEmpty()) {
                    Text("No pills or visits scheduled for this day.", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                due.sortedBy { it.time }.forEach { plan ->
                    Text(listOfNotNull(plan.time.toString(), plan.name, doseLogs[plan.id]?.status?.label).joinToString(" · "),
                        style = MaterialTheme.typography.bodyMedium)
                }
                visits.forEach { visit ->
                    Text("${visit.time} · ${visit.title}" + if (visit.completed) " · Completed" else "",
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Open care plans")
        }
    }
}
