package dev.noobiegg.cyclekeep

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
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

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
internal fun CalendarScreen(entries: List<DayEntry>, busy: Boolean, periodDays: Int, developerMode: Boolean,
                            reduceMotion: Boolean, edit: (LocalDate) -> Unit) {
    val cellHeight = (60 * LocalDensity.current.fontScale.coerceAtLeast(1f)).dp
    val today = LocalDate.now()
    val timeline = remember(entries) { PhaseTimeline(entries) }
    val pager = rememberPagerState(initialPage = monthIndex(YearMonth.from(today)), pageCount = { monthCount })
    val scope = rememberCoroutineScope()
    var selectedText by rememberSaveable { mutableStateOf(today.toString()) }
    val selected = LocalDate.parse(selectedText)
    val month = firstMonth.plusMonths(pager.currentPage.toLong())
    var menu by remember { mutableStateOf(false) }
    var jumpYear by remember { mutableStateOf(month.year.toString()) }
    fun navigate(target: YearMonth, date: LocalDate = target.atDay(1)) {
        selectedText = date.toString()
        scope.launch {
            if (reduceMotion) pager.scrollToPage(monthIndex(target))
            else pager.animateScrollToPage(monthIndex(target))
        }
    }
    fun returnToday() { navigate(YearMonth.from(today), today) }
    LaunchedEffect(pager.settledPage) {
        val settledMonth = firstMonth.plusMonths(pager.settledPage.toLong())
        if (YearMonth.from(LocalDate.parse(selectedText)) != settledMonth) selectedText = settledMonth.atDay(1).toString()
    }
    Text(selected.format(calendarDateFormat), style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.fillMaxWidth().combinedClickable(onClick = {}, onDoubleClick = { returnToday() })
            .semantics { contentDescription = "Selected date. Double tap to return to today" })
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(horizontal = 8.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    TextButton(onClick = { jumpYear = month.year.toString(); menu = true }, modifier = Modifier.testTag("month-picker")) {
                        Text("${month.format(monthFormat)} ▾", fontFamily = FontFamily.Serif, fontSize = 20.sp)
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
                IconButton(onClick = { navigate(month.minusMonths(1)) }, enabled = pager.currentPage > 0,
                    modifier = Modifier.semantics { contentDescription = "Previous month" }) { Text("↑", fontSize = 24.sp) }
                IconButton(onClick = { navigate(month.plusMonths(1)) }, enabled = pager.currentPage < monthCount - 1,
                    modifier = Modifier.semantics { contentDescription = "Next month" }) { Text("↓", fontSize = 24.sp) }
            }
            Text("Swipe to change month. Double-tap a day for today.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth()) {
                listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach {
                    Text(it.take(1), Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall)
                }
            }
            VerticalPager(state = pager, modifier = Modifier.fillMaxWidth().height(cellHeight * 6 + 40.dp).testTag("month-pager"),
                key = { it }) { index ->
                val pageMonth = firstMonth.plusMonths(index.toLong())
                val offset = pageMonth.atDay(1).dayOfWeek.value - 1
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(6) { row ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            repeat(7) { column ->
                                val day = row * 7 + column - offset + 1
                                if (day !in 1..pageMonth.lengthOfMonth()) Spacer(Modifier.weight(1f).height(cellHeight))
                                else {
                                    val date = pageMonth.atDay(day)
                                    val record = entries.find { it.date == date }
                                    val phase = timeline.phaseOn(date)
                                    val expected = CyclePattern.expected(entries, date, periodDays)
                                    val description = "${date.format(calendarDateFormat)}, ${record?.flow?.label ?: if (expected) "expected period, not logged" else "not logged"}${phase?.let { ", ${it.label}, carried from your log" } ?: ""}"
                                    Surface(modifier = Modifier.weight(1f).height(cellHeight).clip(RoundedCornerShape(12.dp))
                                        .combinedClickable(onClick = { selectedText = date.toString() }, onDoubleClick = { returnToday() })
                                        .semantics { contentDescription = description }, shape = RoundedCornerShape(12.dp),
                                        border = if (date == selected || date == today) BorderStroke(if (date == selected) 2.dp else 1.dp, MaterialTheme.colorScheme.primary) else null,
                                        color = if (record?.flow?.isPeriod == true) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface) {
                                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                            Text(day.toString(), style = MaterialTheme.typography.bodyMedium)
                                            Text(phase?.symbol ?: record?.flow?.symbol?.takeIf(String::isNotEmpty) ?: if (expected) "◇" else " ", fontSize = 16.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            HorizontalDivider()
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Column(Modifier.weight(1f).widthIn(min = 180.dp)) {
                    Text("🩸 Bleeding   · Spotting   ○ No bleeding", style = MaterialTheme.typography.bodySmall)
                    Text("◇ Expected period · not logged", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(onClick = { edit(selected) }, enabled = !busy && (developerMode || selected <= today)) {
                    Text(if (entries.any { it.date == selected }) "Edit this day" else "Log this day")
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                CyclePhase.entries.forEach { Text(it.display, style = MaterialTheme.typography.bodySmall) }
            }
            Text("A phase carries forward from the day you mark it until the next phase or period start. Bleeding details are separate.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    val entry = entries.find { it.date == selected }
    val selectedPhase = timeline.phaseOn(selected)
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(selected.format(calendarDateFormat), fontWeight = FontWeight.SemiBold)
            Text(entry?.let { listOfNotNull(it.flow.label.takeUnless { label -> label == Flow.UNKNOWN.label }, selectedPhase?.let { phase -> "${phase.display} · from your log" },
                if (it.periodStart) "Period started" else null, it.symptoms.takeIf { symptoms -> symptoms.isNotEmpty() }?.joinToString(", "), it.note.takeIf(String::isNotBlank)).ifEmpty { listOf("No daily details logged") }.joinToString("\n") }
                ?: selectedPhase?.let { "${it.display} · carried from your last phase change. No daily details logged." }
                ?: "Nothing logged. Select Log this day to add an entry.", style = MaterialTheme.typography.bodyMedium)
        }
    }
}
