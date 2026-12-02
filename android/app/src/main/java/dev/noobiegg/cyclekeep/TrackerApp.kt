package dev.noobiegg.cyclekeep

import android.app.DatePickerDialog
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntOffset
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val dayFormat = DateTimeFormatter.ofPattern("d MMM yyyy")
private val fullDateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM")

@Composable
fun TrackerApp(model: TrackerViewModel) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var editing by remember { mutableStateOf<LocalDate?>(null) }
    var deleteTarget by remember { mutableStateOf<DayEntry?>(null) }
    var passwordMode by remember { mutableStateOf<String?>(null) }
    var importUri by remember { mutableStateOf<Uri?>(null) }
    var csvConfirm by remember { mutableStateOf(false) }
    var undoConfirm by remember { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { model.writeExport(it) }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { model.writeExport(it) }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) { importUri = it; passwordMode = "import" }
    }
    LaunchedEffect(model.outputKind) {
        when (model.outputKind) {
            "backup" -> { model.exportPickerLaunched(); export.launch("cyclekeep-${LocalDate.now()}.cyclekeep") }
            "csv" -> { model.exportPickerLaunched(); csv.launch("cyclekeep-${LocalDate.now()}.csv") }
        }
    }
    LaunchedEffect(model.message) {
        model.message?.let { snackbar.showSnackbar(it); model.consumeMessage() }
    }
    BackHandler(enabled = tab != 0 && editing == null) { tab = 0 }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { BubbleNavigation(tab, model.reduceMotion) { tab = it } },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 1120.dp).fillMaxWidth().padding(horizontal = 24.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Default.FavoriteBorder, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(10.dp).size(20.dp))
                    }
                    Text("cyclekeep.", fontSize = 23.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp))
                    Spacer(Modifier.weight(1f))
                    Text(if (model.developerMode) "TEST SANDBOX" else "ON THIS DEVICE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                if (model.developerMode) Surface(modifier = Modifier.padding(bottom = 16.dp), color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Developer mode · separate test history", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                        TextButton(onClick = { model.chooseDeveloperMode(false) }, enabled = !model.busy) { Text("Exit") }
                    }
                }
                if (model.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (model.loadError) {
                    InfoCard("Your history needs attention", "Local history could not be opened. It has not been replaced. Keep app storage intact; clearing it would remove the only local copy.")
                    Button(onClick = model::reload, enabled = !model.busy) { Text("Try again") }
                } else {
                    key(tab) {
                        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                            when (tab) {
                                0 -> TodayScreen(model.entries, model.busy, { editing = it }, { tab = 1 }, model.reduceMotion)
                                1 -> CalendarScreen(model.entries, model.busy, model.periodDays, model.developerMode) { editing = it }
                                2 -> HistoryScreen(model.entries, model.busy) { editing = it }
                                3 -> DataScreen(model, { passwordMode = "export" }, { import.launch(arrayOf("*/*")) }, { csvConfirm = true }, { undoConfirm = true })
                            }
                        }
                    }
                }
            }
        }
    }
    editing?.let { date ->
        EntryDialog(date, model.entries.find { it.date == date }, model.busy, model.entries, model.periodDays, model.cycleDays, model.developerMode,
            onDismiss = { editing = null },
            onSave = { entry, confirmed -> model.save(entry, confirmed) { editing = null } },
            onDelete = { deleteTarget = it; editing = null })
    }
    deleteTarget?.let { target ->
        ConfirmDialog("Delete this entry?", "Remove the entry for ${target.date.format(dayFormat)}? Existing exported backups will still contain their old copies.", "Delete entry",
            { deleteTarget = null }, { model.delete(target); deleteTarget = null })
    }
    passwordMode?.let { mode ->
        PasswordDialog(mode == "export", onDismiss = { passwordMode = null; importUri = null }) { passphrase ->
            if (mode == "export") model.prepareExport("backup", passphrase)
            else importUri?.let { model.readBackup(it, passphrase) } ?: passphrase.fill('\u0000')
            passwordMode = null
            importUri = null
        }
    }
    model.preview?.let { records ->
        val range = if (records.isEmpty()) "This backup is empty." else "${records.first().date.format(dayFormat)} to ${records.last().date.format(dayFormat)}."
        ConfirmDialog("Review your backup", "${records.size} entries. $range\n\nReplace the ${model.entries.size} entries on this device? An encrypted pre-restore copy will be kept here so you can undo this restore.", "Replace history", model::dismissPreview, model::restore, !model.busy)
    }
    if (csvConfirm) ConfirmDialog("Export a readable CSV?", "Anyone with this file can read your dates, symptoms, and notes. CSV is for viewing, not full recovery. Use an encrypted backup to restore your history.", "Export CSV", { csvConfirm = false }, { model.prepareExport("csv"); csvConfirm = false })
    if (undoConfirm) ConfirmDialog("Recover pre-restore history?", "This replaces all entries currently on this device, including changes made since the last restore, with the copy kept before that restore.", "Recover previous history", { undoConfirm = false }, { model.undoRestore(); undoConfirm = false })
}

@Composable
private fun PageTitle(title: String, eyebrow: String, subtitle: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(eyebrow.uppercase(), style = MaterialTheme.typography.labelSmall, letterSpacing = 1.2.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(title, fontFamily = FontFamily.Serif, fontSize = 32.sp, lineHeight = 38.sp)
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun TodayScreen(entries: List<DayEntry>, busy: Boolean, edit: (LocalDate) -> Unit, calendar: () -> Unit, reduceMotion: Boolean) {
    val today = LocalDate.now()
    PageTitle("A moment for you.", today.format(fullDateFormat))
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val wide = maxWidth >= 700.dp
        if (wide) Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            CycleCard(entries, Modifier.weight(1f))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) { TodayActions(entries, today, busy, edit, calendar, reduceMotion) }
        } else Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            CycleCard(entries, Modifier.fillMaxWidth(), compact = true)
            TodayActions(entries, today, busy, edit, calendar, reduceMotion)
        }
    }
    if (entries.isEmpty()) InfoCard("A fresh start, on your terms.", "Log today or add dates you remember. Nothing is filled in for you, and no account is needed.")
}

@Composable
private fun CycleCard(entries: List<DayEntry>, modifier: Modifier, compact: Boolean = false) {
    val cycleDay = Records.cycleDay(entries)
    val lastStart = entries.lastOrNull { it.periodStart }
    val primary = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outlineVariant
    Surface(modifier, shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(if (compact) 20.dp else 28.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(if (compact) 12.dp else 16.dp)) {
            Text("YOUR CYCLE, AT A GLANCE", style = MaterialTheme.typography.labelSmall, letterSpacing = 1.4.sp, color = MaterialTheme.colorScheme.primary)
            Box(Modifier.size(if (compact) 160.dp else 210.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val inset = 10.dp.toPx()
                    val diameter = size.width - inset * 2
                    drawCircle(outline, diameter / 2, style = Stroke(5.dp.toPx()))
                    // Decorative accent, deliberately not a predicted progress percentage.
                    drawArc(primary, 235f, 50f, false, Offset(inset, inset), Size(diameter, diameter), style = Stroke(5.dp.toPx(), cap = StrokeCap.Round))
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (cycleDay != null) "Cycle day" else "Your own", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(cycleDay?.toString() ?: "rhythm", fontFamily = FontFamily.Serif, fontSize = if (cycleDay == null) 30.sp else 52.sp)
                    Text(if (cycleDay != null) "from your logged start" else "begins with a note", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Text(lastStart?.let { "Last period started ${it.date.format(dayFormat)}" } ?: "No period start logged yet", textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyMedium)
            HorizontalDivider(color = outline)
            val estimate = CyclePattern.nextStart(entries)
            val completed = CyclePattern.intervals(entries).size
            Text(estimate?.let { "Next period around ${it.format(dayFormat)} · estimate" }
                ?: "$completed of 4 completed cycles · learning your pattern", textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (estimate != null) Text("Based on your last ${CyclePattern.intervals(entries).size} cycles. Timing can vary; this does not predict ovulation.",
                textAlign = TextAlign.Center, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun TodayActions(entries: List<DayEntry>, today: LocalDate, busy: Boolean, edit: (LocalDate) -> Unit, calendar: () -> Unit, reduceMotion: Boolean) {
    val entry = entries.find { it.date == today }
    val interaction = remember { MutableInteractionSource() }
    Surface(onClick = { edit(today) }, enabled = !busy, interactionSource = interaction,
        modifier = Modifier.fillMaxWidth().pressScale(interaction, reduceMotion), shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface, border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Row(Modifier.padding(22.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Icon(if (entry == null) Icons.Default.Add else Icons.Default.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(if (entry == null) "How are you today?" else "Today, noted.", fontWeight = FontWeight.SemiBold)
                Text(entry?.let { "${it.flow.label} · tap to edit" } ?: "A quick check-in, just for you.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("This week", fontWeight = FontWeight.SemiBold)
        TextButton(onClick = calendar) { Text("Open calendar") }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        repeat(7) { index ->
            val date = monday.plusDays(index.toLong())
            val entry = entries.find { it.date == date }
            Surface(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable(enabled = !busy && date <= today) { edit(date) }
                .semantics { contentDescription = "${date.format(fullDateFormat)}, ${entry?.flow?.label ?: "not logged"}" },
                color = if (date == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(date.dayOfWeek.name.take(1), style = MaterialTheme.typography.labelSmall)
                    Text(date.dayOfMonth.toString(), fontWeight = FontWeight.Medium)
                    Text(entry?.flow?.symbol ?: " ", fontSize = 12.sp)
                }
            }
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Lock, null, Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("  Saved here. Only exported when you choose.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun CalendarScreen(entries: List<DayEntry>, busy: Boolean, periodDays: Int, developerMode: Boolean, edit: (LocalDate) -> Unit) {
    val context = LocalContext.current
    val today = LocalDate.now()
    var monthText by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
    var selectedText by rememberSaveable { mutableStateOf(today.toString()) }
    val month = YearMonth.parse(monthText)
    val selected = LocalDate.parse(selectedText)
    val entry = entries.find { it.date == selected }
    var historyMenu by remember { mutableStateOf(false) }
    val recordedMonths = entries.groupBy { YearMonth.from(it.date) }.toSortedMap(compareByDescending { it })
    PageTitle("Your calendar.", "Every month, in view")
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            OutlinedButton(onClick = { historyMenu = true }, enabled = recordedMonths.isNotEmpty()) { Text("Browse logged months") }
            DropdownMenu(expanded = historyMenu, onDismissRequest = { historyMenu = false }, modifier = Modifier.heightIn(max = 360.dp)) {
                recordedMonths.forEach { (recordedMonth, days) ->
                    DropdownMenuItem(text = { Text("${recordedMonth.format(DateTimeFormatter.ofPattern("MMMM yyyy"))} · ${days.size} days") }, onClick = {
                        monthText = recordedMonth.toString()
                        selectedText = days.minBy { it.date }.date.toString()
                        historyMenu = false
                    })
                }
            }
        }
        TextButton(modifier = Modifier.semantics { contentDescription = "Return calendar to today" }, onClick = { monthText = YearMonth.now().toString(); selectedText = today.toString() }) { Text("Today") }
    }
    Text(if (developerMode) "Tap the month to jump to any date. Past and future test days are editable; cycle-start restrictions are off."
        else "Browse earlier months with the arrows, or tap the month to jump to a date.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = {
                    DatePickerDialog(context, { _, year, monthIndex, day ->
                        val date = LocalDate.of(year, monthIndex + 1, day)
                        selectedText = date.toString()
                        monthText = YearMonth.from(date).toString()
                    }, selected.year, selected.monthValue - 1, selected.dayOfMonth).apply {
                        datePicker.maxDate = if (developerMode) LocalDate.of(9999, 12, 31).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli() else System.currentTimeMillis()
                        datePicker.minDate = LocalDate.of(1900, 1, 1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                    }.show()
                }, modifier = Modifier.weight(1f)) {
                    Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif)
                }
                IconButton(onClick = { monthText = month.minusMonths(1).toString(); selectedText = month.minusMonths(1).atDay(1).toString() }, enabled = month > YearMonth.of(1900, 1)) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous month") }
                IconButton(onClick = { monthText = month.plusMonths(1).toString(); selectedText = month.plusMonths(1).atDay(1).toString() }, enabled = month < YearMonth.of(9999, 12)) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next month") }
            }
            Row(Modifier.fillMaxWidth()) { listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) } }
            val offset = month.atDay(1).dayOfWeek.value - 1
            val rows = (offset + month.lengthOfMonth() + 6) / 7
            repeat(rows) { row ->
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    repeat(7) { column ->
                        val day = row * 7 + column - offset + 1
                        if (day !in 1..month.lengthOfMonth()) Spacer(Modifier.weight(1f))
                        else {
                            val date = month.atDay(day)
                            val record = entries.find { it.date == date }
                            val expected = CyclePattern.expected(entries, date, periodDays)
                            Surface(onClick = { selectedText = date.toString() }, modifier = Modifier.weight(1f).heightIn(min = 62.dp)
                                .semantics { contentDescription = "${date.format(fullDateFormat)}, ${record?.flow?.label ?: if (expected) "expected period day, not logged" else "not logged"}${if (record?.periodStart == true) ", period started" else ""}" },
                                shape = RoundedCornerShape(12.dp),
                                border = if (date == selected || date == today) androidx.compose.foundation.BorderStroke(if (date == selected) 2.dp else 1.dp, MaterialTheme.colorScheme.primary) else null,
                                color = if (record?.flow?.isPeriod == true) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface) {
                                Column(Modifier.padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(day.toString(), color = if (date > today) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                                    Text(record?.flow?.symbol ?: if (expected) "◇" else " ", fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }
            Text("🩸 Bleeding   · Spotting   ○ No bleeding\n◇ Expected period · not logged", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    InfoCard(selected.format(fullDateFormat), entry?.let { "${it.flow.label}${if (it.periodStart) " · Period started" else ""}${if (it.symptoms.isEmpty()) "" else "\n${it.symptoms.joinToString(", ")}"}${if (it.note.isBlank()) "" else "\n${it.note}"}" } ?: if (CyclePattern.expected(entries, selected, periodDays)) "Expected period day, based on your preferred duration. Log this day to confirm or correct it." else "Nothing logged. An empty day does not mean no bleeding.")
    Button(onClick = { edit(selected) }, enabled = !busy && (developerMode || selected <= today)) { Text(if (entry == null) "Log this day" else "Edit this day") }
    Text("Expected days stop at your preferred duration or a logged end of bleeding. They are never saved as observations.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun HistoryScreen(entries: List<DayEntry>, busy: Boolean, edit: (LocalDate) -> Unit) {
    PageTitle("A history that stays.", "Your notes, over time", "${entries.size} logged days · ${entries.count { it.periodStart }} period starts")
    if (entries.isEmpty()) InfoCard("Your history starts here.", "Add a day from Today or Calendar. You can include past dates you remember.")
    entries.sortedByDescending { it.date }.groupBy { YearMonth.from(it.date) }.forEach { (month, days) ->
        Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        days.forEach { entry ->
            Surface(onClick = { edit(entry.date) }, enabled = !busy, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(entry.flow.symbol, fontSize = 22.sp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${entry.date.format(dayFormat)} · ${entry.flow.label}", fontWeight = FontWeight.Medium)
                        if (entry.periodStart) Text("Period started", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        if (entry.symptoms.isNotEmpty()) Text(entry.symptoms.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (entry.note.isNotBlank()) Text(entry.note, style = MaterialTheme.typography.bodyMedium)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                }
            }
        }
    }
}

@Composable
private fun DataScreen(model: TrackerViewModel, backup: () -> Unit, restore: () -> Unit, csv: () -> Unit, undo: () -> Unit) {
    PageTitle("Yours to keep.", "Your data, your choice")
    InfoCard("${model.entries.size} entries on this device", "Stored locally with a device-held encryption key. No account, analytics, or network access. A separate app lock is not included yet; use your device screen lock.")
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Keep a second copy", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif)
            Text("An encrypted backup can be restored on another device with its passphrase. Keep both somewhere you can access if you lose this device.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Button(onClick = backup, enabled = !model.busy, modifier = Modifier.fillMaxWidth()) { Text("Export encrypted backup") }
            OutlinedButton(onClick = restore, enabled = !model.busy, modifier = Modifier.fillMaxWidth()) { Text("Restore encrypted backup") }
            TextButton(onClick = csv, enabled = !model.busy) { Text("Export readable CSV") }
            model.exportLabel?.let { Text("Last successful export: $it\nThis timestamp does not verify that the exported file still exists.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (model.hasPrevious) TextButton(onClick = undo, enabled = !model.busy) { Text("Recover pre-restore history") }
        }
    }

    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Make it yours", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("System", "Light", "Dark").forEach { choice -> FilterChip(selected = model.theme == choice, onClick = { model.chooseTheme(choice) }, label = { Text(choice) }) }
            }
            SettingSwitch("Reduce motion", "System animation preferences also apply.", model.reduceMotion, model::setMotion)
            SettingSwitch("Allow screenshots", "Off by default, including the recent-apps preview.", model.allowScreenshots, model::setScreenshots)
        }
    }
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Your pattern", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif)
            NumberPreference("Usual period length", model.periodDays, 1..14, model::choosePeriodDays)
            NumberPreference("Usual cycle length", model.cycleDays, 15..90, model::chooseCycleDays)
            Text("Period length marks expected days without filling in bleeding records. Cycle length helps catch accidental starts until four completed cycles are available.", style = MaterialTheme.typography.bodySmall)
        }
    }
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SettingSwitch("Developer mode", "Separate test history for logging, exports and restore. Exit to return to your own history.", model.developerMode) { model.chooseDeveloperMode(it) }
            if (model.developerMode) {
                Text("Log any past or future test day, including consecutive period starts. Backups and restore apply only to this sandbox.", style = MaterialTheme.typography.bodySmall)
                Button(onClick = { model.loadSamples() }, enabled = !model.busy) { Text("Load six sample cycles") }
                OutlinedButton(onClick = { model.loadSamples(true) }, enabled = !model.busy) { Text("Reset test history") }
                Text("Emoji preview", fontWeight = FontWeight.SemiBold)
                listOf("🩸 Menstruation", "🌱 Follicular", "🌼 Ovulation", "🍃 Luteal", "· Spotting", "○ No bleeding").forEach {
                    Text(it, fontSize = 20.sp)
                }
                Text("Phase symbols are a visual preview, not calculated phases. Try all flow levels, symptoms, themes, calendar edits and backup recovery here.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    Text("Cyclekeep · private, on this device\nFor personal reference, not diagnosis or contraception. Laptop and watch sync are still planned.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun NumberPreference(title: String, value: Int, range: IntRange, change: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        IconButton(onClick = { change(value - 1) }, enabled = value > range.first) { Text("−", modifier = Modifier.semantics { contentDescription = "Decrease $title" }, fontSize = 24.sp) }
        Text("$value d", style = MaterialTheme.typography.labelLarge)
        IconButton(onClick = { change(value + 1) }, enabled = value < range.last) { Icon(Icons.Default.Add, "Increase $title") }
    }
}

@Composable
private fun SettingSwitch(title: String, subtitle: String, value: Boolean, change: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = value, onCheckedChange = change, modifier = Modifier.semantics { contentDescription = title })
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun BubbleNavigation(selected: Int, reduceMotion: Boolean, select: (Int) -> Unit) {
    val labels = listOf("Today", "Calendar", "History", "Your data")
    val icons = listOf(Icons.Default.Home, Icons.Default.DateRange, Icons.AutoMirrored.Filled.List, Icons.Default.Lock)
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Box(Modifier.fillMaxWidth().navigationBarsPadding(), contentAlignment = Alignment.Center) {
            BoxWithConstraints(Modifier.widthIn(max = 660.dp).fillMaxWidth().height(78.dp)) {
                val width = 66.dp
                val x by animateDpAsState(maxWidth / 4 * (selected + 0.5f) - width / 2,
                    animationSpec = if (reduceMotion) snap() else spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow), label = "navigation bubble")
                Box(Modifier.offset { IntOffset(x.roundToPx(), 7.dp.roundToPx()) }.size(width, 38.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer))
                Row(Modifier.fillMaxSize()) {
                    labels.forEachIndexed { index, label ->
                        val interaction = remember { MutableInteractionSource() }
                        val scale by animateFloatAsState(if (selected == index) 1.12f else 1f, if (reduceMotion) snap() else spring(dampingRatio = Spring.DampingRatioMediumBouncy), label = "nav icon")
                        val tint by animateColorAsState(if (selected == index) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, if (reduceMotion) snap() else tween(200), label = "nav tint")
                        Column(Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(14.dp)).clickable(interactionSource = interaction, indication = null) { select(index) }.pressScale(interaction, reduceMotion).padding(top = 15.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(11.dp)) {
                            Icon(icons[index], contentDescription = null, tint = tint, modifier = Modifier.size(22.dp).scale(scale))
                            Text(label, color = tint, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Modifier.pressScale(interaction: MutableInteractionSource, reduce: Boolean): Modifier {
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed && !reduce) 0.94f else 1f, if (reduce) snap() else spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "press response")
    return scale(scale)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryDialog(initialDate: LocalDate, existing: DayEntry?, busy: Boolean, entries: List<DayEntry>, periodDays: Int, cycleDays: Int, developerMode: Boolean, onDismiss: () -> Unit, onSave: (DayEntry, Boolean) -> Unit, onDelete: (DayEntry) -> Unit) {
    val conflict = if (developerMode) null else CyclePattern.conflict(entries, initialDate, periodDays)
    val early = !developerMode && existing?.periodStart != true && CyclePattern.early(entries, initialDate, cycleDays)
    var earlyConfirmed by remember { mutableStateOf(false) }
    var flow by remember { mutableStateOf(existing?.flow ?: Flow.NONE) }
    var started by remember { mutableStateOf(existing?.periodStart ?: false) }
    var symptoms by remember { mutableStateOf(existing?.symptoms ?: emptyList()) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    // The date is fixed while editing so an accidental date change cannot duplicate or overwrite another record.
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (existing == null) "Log your day" else "Revisit your day", fontFamily = FontFamily.Serif) },
        text = {
            Column(Modifier.heightIn(max = 570.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(initialDate.format(fullDateFormat), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                Text("Bleeding", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Flow.entries.forEach { option -> FilterChip(selected = flow == option, onClick = { flow = option; if (!option.isPeriod) started = false }, label = { Text(option.label) }) }
                }
                if (flow.isPeriod) {
                    if (conflict == null || existing?.periodStart == true) {
                        SettingSwitch("Period started this day", "Only the first bleeding day starts a new cycle.", started, { started = it; earlyConfirmed = false })
                        if (started && early) SettingSwitch("A new period started early", "This is before the expected end of your current cycle. Confirm a genuinely new period, not another bleeding day.", earlyConfirmed, { earlyConfirmed = it })
                    } else Text("Period already started ${conflict.format(dayFormat)}. Log bleeding here, or edit that original start to correct its date.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
                Text("Anything to note? Optional", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    symptomOptions.forEach { symptom -> FilterChip(selected = symptom in symptoms, onClick = { symptoms = if (symptom in symptoms) symptoms - symptom else symptoms + symptom }, label = { Text(symptom) }) }
                }
                OutlinedTextField(note, onValueChange = { if (it.length <= 500) note = it }, label = { Text("A small note (optional)") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth(), supportingText = { Text("${note.length}/500") })
                if (existing != null) TextButton(onClick = { onDelete(existing) }, enabled = !busy) { Text("Delete entry", color = MaterialTheme.colorScheme.error) }
                Text("Saved on this device. Use Your data to keep an exported backup.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { Button(onClick = { onSave(DayEntry(initialDate, flow, started, symptoms, note.trim()), earlyConfirmed) }, enabled = !busy && (!started || !early || earlyConfirmed)) { Text("Save entry") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
private fun PasswordDialog(exporting: Boolean, onDismiss: () -> Unit, confirm: (CharArray) -> Unit) {
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (exporting) "Protect your backup" else "Unlock your backup", fontFamily = FontFamily.Serif) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(if (exporting) "Choose a passphrase of at least 12 characters. Keep it outside this device. There is no password reset or developer recovery key." else "Enter the passphrase used for this backup. You’ll review its dates and entry count before anything is replaced.")
            OutlinedTextField(password, onValueChange = { password = it }, label = { Text("Backup passphrase") }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false), singleLine = true)
            if (exporting) OutlinedTextField(repeat, onValueChange = { repeat = it }, label = { Text("Repeat passphrase") }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false), singleLine = true)
            if (exporting && repeat.isNotEmpty() && password != repeat) Text("The passphrases do not match.", color = MaterialTheme.colorScheme.error)
        } },
        confirmButton = { Button(onClick = { val chars = password.toCharArray(); password = ""; repeat = ""; confirm(chars) }, enabled = if (exporting) password.length >= 12 && password == repeat else password.isNotEmpty()) { Text(if (exporting) "Choose backup location" else "Preview backup") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
private fun ConfirmDialog(title: String, message: String, action: String, dismiss: () -> Unit, confirm: () -> Unit, enabled: Boolean = true) {
    AlertDialog(onDismissRequest = { if (enabled) dismiss() }, title = { Text(title, fontFamily = FontFamily.Serif) }, text = { Text(message) },
        confirmButton = { Button(onClick = confirm, enabled = enabled) { Text(action) } },
        dismissButton = { TextButton(onClick = dismiss, enabled = enabled) { Text("Cancel") } })
}
