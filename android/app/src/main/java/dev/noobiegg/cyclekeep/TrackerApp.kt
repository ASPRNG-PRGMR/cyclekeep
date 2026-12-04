package dev.noobiegg.cyclekeep

import android.app.DatePickerDialog
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.core.content.FileProvider
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

private val dayFormat = DateTimeFormatter.ofPattern("d MMM yyyy")
private val fullDateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM")

private data class ScreenDestination(val tab: Int, val careOpen: Boolean)

@Composable
fun TrackerApp(model: TrackerViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var careOpen by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<LocalDate?>(null) }
    var deleteTarget by remember { mutableStateOf<DayEntry?>(null) }
    var passwordMode by remember { mutableStateOf<String?>(null) }
    var importUri by remember { mutableStateOf<Uri?>(null) }
    var csvConfirm by remember { mutableStateOf(false) }
    var undoConfirm by remember { mutableStateOf(false) }
    var dismissedUpdateVersion by rememberSaveable { mutableStateOf<String?>(null) }
    val showingSettings = tab == 3 && !careOpen && !model.loadError
    val snackbar = remember { SnackbarHostState() }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { model.writeExport(it) }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { model.writeExport(it) }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) { importUri = it; passwordMode = "import" }
    }
    LaunchedEffect(model.outputKind) {
        when (model.outputKind) {
            "backup" -> { model.exportPickerLaunched(); export.launch("cyclekeep-${LocalDate.now()}.cyclekeep") }
            "update-backup" -> { model.exportPickerLaunched(); export.launch("cyclekeep-before-update-${LocalDate.now()}.cyclekeep") }
            "csv" -> { model.exportPickerLaunched(); csv.launch("cyclekeep-${LocalDate.now()}.csv") }
        }
    }
    LaunchedEffect(model.message) {
        model.message?.let { snackbar.showSnackbar(it); model.consumeMessage() }
    }
    LaunchedEffect(showingSettings, model.availableUpdate?.version) {
        if (showingSettings) model.availableUpdate?.let { dismissedUpdateVersion = it.version }
    }
    BackHandler(enabled = (tab != 0 || careOpen) && editing == null) { if (careOpen) careOpen = false else tab = 0 }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = { BubbleNavigation(tab, model.reduceMotion) { tab = it; careOpen = false } },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter) {
            Column(Modifier.widthIn(max = 960.dp).fillMaxWidth().padding(horizontal = 16.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = MaterialTheme.colorScheme.primary, shape = RoundedCornerShape(12.dp)) {
                        Icon(Icons.Default.FavoriteBorder, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.padding(10.dp).size(20.dp))
                    }
                    Text("cyclekeep.", fontSize = 23.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 10.dp))
                    Spacer(Modifier.weight(1f))
                    Text(if (model.developerMode) "TEST" else "PRIVATE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                if (model.developerMode) Surface(modifier = Modifier.padding(bottom = 16.dp), color = MaterialTheme.colorScheme.secondaryContainer, shape = RoundedCornerShape(12.dp)) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Developer test history", Modifier.weight(1f), style = MaterialTheme.typography.labelMedium)
                        TextButton(onClick = { model.chooseDeveloperMode(false) }, enabled = !model.busy) { Text("Exit") }
                    }
                }
                if (model.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (model.loadError) {
                    InfoCard("Your history needs attention", "Local history could not be opened. It has not been replaced. Keep app storage intact; clearing it would remove the only local copy.")
                    Button(onClick = model::reload, enabled = !model.busy) { Text("Try again") }
                } else {
                    key(model.developerMode) {
                        ScreenTransition(ScreenDestination(tab, careOpen), model.reduceMotion) { screen ->
                            if (screen.careOpen) CareScreen(model) { careOpen = false } else when (screen.tab) {
                                0 -> TodayScreen(model, { editing = it }, { tab = 1 }, { deleteTarget = it }, { careOpen = true })
                                1 -> CalendarScreen(model.entries, model.busy, model.periodDays, model.developerMode, model.reduceMotion) { editing = it }
                                2 -> HistoryScreen(model.entries, model.busy) { editing = it }
                                3 -> DataScreen(model, { passwordMode = "export" }, { import.launch(arrayOf("*/*")) }, { csvConfirm = true }, { undoConfirm = true }, { careOpen = true },
                                    { passwordMode = "update" }, {
                                        val apk = model.readyUpdateApk
                                        if (apk == null || !apk.exists() || !model.updateBackupVerified || model.busy) {
                                            scope.launch { snackbar.showSnackbar("Prepare a verified backup and download the update first.") }
                                        } else {
                                            try {
                                                if (!context.packageManager.canRequestPackageInstalls()) {
                                                    val appUri = Uri.fromParts("package", context.packageName, null)
                                                    context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, appUri))
                                                } else {
                                                    val uri = FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
                                                    context.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
                                                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                                                }
                                            } catch (_: Exception) {
                                                scope.launch { snackbar.showSnackbar("Couldn’t open Android’s installer. Your backup and current app are unchanged.") }
                                            }
                                        }
                                    })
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
        PasswordDialog(mode != "import", onDismiss = { passwordMode = null; importUri = null }) { passphrase ->
            if (mode == "export") model.prepareExport("backup", passphrase)
            else if (mode == "update") model.prepareExport("update-backup", passphrase)
            else importUri?.let { model.readBackup(it, passphrase) } ?: passphrase.fill('\u0000')
            passwordMode = null
            importUri = null
        }
    }
    model.preview?.let { snapshot ->
        val records = snapshot.entries
        val range = if (records.isEmpty()) "No daily entries in this backup." else "${records.first().date.format(dayFormat)} to ${records.last().date.format(dayFormat)}."
        ConfirmDialog("Review your backup", "${records.size} daily entries, ${snapshot.care.plans.size} pill plans, ${snapshot.care.doses.size} pill logs and ${snapshot.care.appointments.size} appointments. $range\n\nReplace all daily entries and care plans on this device? Older backups have no care plans, so restoring one clears current plans. An encrypted pre-restore copy will be kept here so you can undo this restore.", "Replace history", model::dismissPreview, model::restore, !model.busy)
    }
    if (csvConfirm) ConfirmDialog("Export a readable CSV?", "Anyone with this file can read your dates, pain, symptoms, and notes. CSV contains daily logs only, not pill plans or appointments. Use an encrypted backup to restore your history.", "Export CSV", { csvConfirm = false }, { model.prepareExport("csv"); csvConfirm = false })
    if (undoConfirm) ConfirmDialog("Recover pre-restore history?", "This replaces all daily entries and care plans currently on this device, including changes made since the last restore, with the copy kept before that restore.", "Recover previous history", { undoConfirm = false }, { model.undoRestore(); undoConfirm = false })
    model.availableUpdate?.takeIf { it.version != dismissedUpdateVersion && !showingSettings && !model.developerMode && !model.loadError &&
        passwordMode == null && model.preview == null && !csvConfirm && !undoConfirm && editing == null && deleteTarget == null }?.let { update ->
        ConfirmDialog("Cyclekeep v${update.version} is available", "Open Settings to export and verify a portable backup before downloading the signed update. Android will ask before installing it.", "Review update",
            { dismissedUpdateVersion = update.version }, { dismissedUpdateVersion = update.version; tab = 3; careOpen = false })
    }
}

@Composable
private fun ScreenTransition(
    destination: ScreenDestination,
    reduceMotion: Boolean,
    content: @Composable (ScreenDestination) -> Unit,
) {
    val enterOffset = with(LocalDensity.current) { 12.dp.roundToPx() }
    val exitOffset = with(LocalDensity.current) { 4.dp.roundToPx() }
    val layoutSign = if (LocalLayoutDirection.current == LayoutDirection.Rtl) -1 else 1
    AnimatedContent(
        targetState = destination,
        modifier = Modifier.fillMaxSize().clipToBounds(),
        label = "screen transition",
        transitionSpec = {
            if (reduceMotion) {
                (EnterTransition.None togetherWith ExitTransition.None).using(null)
            } else {
                val direction = when {
                    targetState.tab != initialState.tab -> targetState.tab.compareTo(initialState.tab)
                    targetState.careOpen -> 1
                    else -> -1
                } * layoutSign
                val enter = fadeIn(tween(185, delayMillis = 40, easing = LinearOutSlowInEasing)) +
                    slideInHorizontally(tween(225, easing = LinearOutSlowInEasing)) { direction * enterOffset }
                val exit = fadeOut(tween(110, easing = LinearEasing)) +
                    slideOutHorizontally(tween(110, easing = FastOutSlowInEasing)) { -direction * exitOffset }
                (enter togetherWith exit).using(null)
            }
        },
    ) { screen ->
        val outgoingScreen = if (screen == destination) Modifier else Modifier
            .clearAndSetSemantics { hideFromAccessibility() }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    // A screen that's fading out can still be visible beneath its replacement.
                    while (true) awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                }
            }
        Column(
            Modifier.fillMaxSize().then(outgoingScreen).verticalScroll(rememberScrollState()).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) { content(screen) }
    }
}

@Composable
private fun PageTitle(title: String, eyebrow: String, subtitle: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(eyebrow.uppercase(), style = MaterialTheme.typography.labelSmall, letterSpacing = 1.2.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(title, fontFamily = FontFamily.Serif, fontSize = 28.sp, lineHeight = 34.sp)
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun TodayScreen(model: TrackerViewModel, edit: (LocalDate) -> Unit, calendar: () -> Unit, delete: (DayEntry) -> Unit, care: () -> Unit) {
    val today = LocalDate.now()
    val existing = model.entries.find { it.date == today }
    PageTitle("Today", today.format(fullDateFormat))
    val editor: @Composable () -> Unit = {
        key(today, existing, model.developerMode) {
            EntryDialog(today, existing, model.busy, model.entries, model.periodDays, model.cycleDays, model.developerMode,
                onDismiss = {}, onSave = { entry, confirmed -> model.save(entry, confirmed) }, onDelete = delete, inline = true)
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth >= 700.dp) Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                CareSummary(model, care)
            CycleCard(model.entries.filter { it.date <= today }, Modifier.fillMaxWidth(), compact = true)
                TodayActions(model.entries, today, model.busy, edit, calendar, model.developerMode)
            }
            Column(Modifier.weight(1f)) { editor() }
        } else Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            editor()
            CareSummary(model, care)
            CycleCard(model.entries.filter { it.date <= today }, Modifier.fillMaxWidth(), compact = true)
            TodayActions(model.entries, today, model.busy, edit, calendar, model.developerMode)
        }
    }
}

@Composable
private fun CycleCard(entries: List<DayEntry>, modifier: Modifier, compact: Boolean = false) {
    val cycleDay = Records.cycleDay(entries)
    val lastStart = entries.filter { it.periodStart }.maxByOrNull { it.date }
    val primary = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outlineVariant
    val fontScale = LocalDensity.current.fontScale
    Surface(modifier, shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Cycle overview", style = MaterialTheme.typography.titleMedium)
            Box(Modifier.size(176.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val inset = 10.dp.toPx()
                    val diameter = size.width - inset * 2
                    drawCircle(outline, diameter / 2, style = Stroke(4.dp.toPx()))
                    drawArc(primary, 235f, 50f, false, Offset(inset, inset), Size(diameter, diameter), style = Stroke(4.dp.toPx(), cap = StrokeCap.Round))
                }
                // Keep the decorative counter within the ring even at large system font sizes.
                Text(cycleDay?.toString() ?: "—", modifier = Modifier.widthIn(max = 132.dp), textAlign = TextAlign.Center,
                    fontSize = ((if ((cycleDay ?: 0) > 999) 36f else 52f) / fontScale).sp,
                    fontWeight = FontWeight.Medium, maxLines = 1)
            }
            Text(if (cycleDay == null) "No period start logged" else "Day $cycleDay · from your logged start", textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            HorizontalDivider(color = outline)
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("LAST PERIOD START", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(lastStart?.date?.format(dayFormat) ?: "Add a start in your check-in", style = MaterialTheme.typography.titleMedium)
                val estimate = CyclePattern.nextStart(entries)
                Text(if (estimate == null) "BUILDING YOUR PATTERN" else "NEXT PERIOD · ESTIMATE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(estimate?.format(dayFormat) ?: "${CyclePattern.intervals(entries).size} of 4 completed cycles", style = MaterialTheme.typography.titleMedium)
                Text(if (estimate == null) "Estimates appear after four recorded cycles." else "Timing may vary. This does not predict ovulation.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun TodayActions(entries: List<DayEntry>, today: LocalDate, busy: Boolean, edit: (LocalDate) -> Unit, calendar: () -> Unit, developerMode: Boolean) {
    val timeline = remember(entries) { PhaseTimeline(entries) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text("This week", fontWeight = FontWeight.SemiBold)
        TextButton(onClick = calendar) { Text("View cycles") }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        val monday = today.minusDays((today.dayOfWeek.value - 1).toLong())
        repeat(7) { index ->
            val date = monday.plusDays(index.toLong())
            val entry = entries.find { it.date == date }
            Surface(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable(enabled = !busy && (developerMode || date <= today)) { edit(date) }
                .semantics { contentDescription = "${date.format(fullDateFormat)}, ${entry?.flow?.label ?: "not logged"}" },
                color = if (date == today) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(date.dayOfWeek.name.take(1), style = MaterialTheme.typography.labelSmall)
                    Text(date.dayOfMonth.toString(), fontWeight = FontWeight.Medium)
                    Text(timeline.phaseOn(date)?.symbol ?: entry?.flow?.symbol?.takeIf(String::isNotEmpty) ?: " ", fontSize = 14.sp)
                }
            }
        }
    }
    val recent = entries.filter { it.date <= today }.sortedByDescending { it.date }.take(3)
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Recent check-ins", style = MaterialTheme.typography.titleMedium)
            if (recent.isEmpty()) Text("Your saved days will appear here. Start with today’s check-in.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            recent.forEachIndexed { index, entry ->
                if (index > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(Modifier.fillMaxWidth().clickable(enabled = !busy) { edit(entry.date) }.padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(timeline.phaseOn(entry.date)?.symbol ?: entry.flow.symbol, fontSize = 22.sp)
                    Column(Modifier.weight(1f)) {
                        Text(entry.date.format(dayFormat), style = MaterialTheme.typography.labelLarge)
                        Text(timeline.phaseOn(entry.date)?.label ?: entry.flow.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Edit ${entry.date.format(dayFormat)}")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HistoryScreen(entries: List<DayEntry>, busy: Boolean, edit: (LocalDate) -> Unit) {
    PageTitle("A history that stays.", "Your notes, over time", "${entries.size} logged days · ${entries.count { it.periodStart }} period starts")
    var query by rememberSaveable { mutableStateOf("") }
    var flowName by rememberSaveable { mutableStateOf<String?>(null) }
    var phaseName by rememberSaveable { mutableStateOf<String?>(null) }
    var startsOnly by rememberSaveable { mutableStateOf(false) }
    var painOnly by rememberSaveable { mutableStateOf(false) }
    val timeline = remember(entries) { PhaseTimeline(entries) }
    val filtered = entries.map { it.copy(phase = timeline.phaseOn(it.date)) }.filter { matchesHistory(it, query, flowName?.let(Flow::valueOf), phaseName?.let(CyclePhase::valueOf), startsOnly) && (!painOnly || (it.pain ?: 0) > 0) }
    OutlinedTextField(query, onValueChange = { query = it }, label = { Text("Search notes or symptoms") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HistoryFilterMenu(flowName?.let { Flow.valueOf(it).label } ?: "All flow", listOf("All flow" to null) + Flow.entries.map { it.label to it.name }) { flowName = it }
        HistoryFilterMenu(phaseName?.let { CyclePhase.valueOf(it).display } ?: "All phases", listOf("All phases" to null) + CyclePhase.entries.map { it.display to it.name }) { phaseName = it }
        FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = startsOnly, onClick = { startsOnly = !startsOnly }, label = { Text("Period starts") })
        FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = painOnly, onClick = { painOnly = !painOnly }, label = { Text("With pain") })
        if (query.isNotBlank() || flowName != null || phaseName != null || startsOnly || painOnly) TextButton(onClick = { query = ""; flowName = null; phaseName = null; startsOnly = false; painOnly = false }) { Text("Clear filters") }
    }
    Text("${filtered.size} of ${entries.size} days", style = MaterialTheme.typography.labelMedium)
    if (filtered.isEmpty() && entries.isNotEmpty()) InfoCard("No matching days", "Try another filter or clear filters to see all entries.")
    if (entries.isEmpty()) InfoCard("Your history starts here.", "Add a day from Today or Cycles. You can include past dates you remember.")
    filtered.sortedByDescending { it.date }.groupBy { YearMonth.from(it.date) }.forEach { (month, days) ->
        Text(month.format(DateTimeFormatter.ofPattern("MMMM yyyy")), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        days.forEach { entry ->
            Surface(onClick = { edit(entry.date) }, enabled = !busy, shape = RoundedCornerShape(16.dp), color = MaterialTheme.colorScheme.surface) {
                Row(Modifier.fillMaxWidth().padding(18.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Text(entry.phase?.symbol ?: entry.flow.symbol, fontSize = 22.sp)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${entry.date.format(dayFormat)} · ${entry.flow.label}", fontWeight = FontWeight.Medium)
                        entry.phase?.let { Text(it.display, style = MaterialTheme.typography.labelMedium) }
                        if (entry.periodStart) Text("Period started", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        if (entry.symptoms.isNotEmpty()) Text(entry.symptoms.joinToString(", "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        entry.pain?.let { Text("Pain $it/10" + (entry.painDuration?.let { duration -> " · ${duration.label}" } ?: ""), style = MaterialTheme.typography.bodyMedium) }
                        if (entry.note.isNotBlank()) Text(entry.note, style = MaterialTheme.typography.bodyMedium)
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null)
                }
            }
        }
    }
}

@Composable
private fun DataScreen(model: TrackerViewModel, backup: () -> Unit, restore: () -> Unit, csv: () -> Unit, undo: () -> Unit, care: () -> Unit,
                       updateBackup: () -> Unit, installUpdate: () -> Unit) {
    PageTitle("Settings", "Make Cyclekeep yours")
    AppUpdateCard(model, updateBackup, installUpdate)
    InfoCard("${model.entries.size} entries on this device", "Stored locally with a device-held encryption key. No account or analytics. Update checks contact GitHub; no history is sent. A separate app lock is not included yet; use your device screen lock.")
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Keep a second copy", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif)
            Text("Export daily logs, pill plans and appointments to a file. Copy it to your laptop or another safe location, then restore it on a replacement phone. Password protection is optional.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                listOf("System", "Light", "Dark").forEach { choice -> FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = model.theme == choice, onClick = { model.chooseTheme(choice) }, label = { Text(choice) }) }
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
                (CyclePhase.entries.map { it.display } + listOf("· Spotting", "○ No bleeding")).forEach {
                    Text(it, fontSize = 20.sp)
                }
                Text("Phase labels are selectable in each day’s log, not calculated phases. Samples include pain, a pill plan and an appointment. Try symptoms, themes, calendar edits and backup recovery here.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    OutlinedButton(onClick = care, modifier = Modifier.fillMaxWidth()) { Text("Care & plans") }
    Text("Cyclekeep · private, on this device\nFor personal reference, not diagnosis or contraception. Keep a backup file outside your phone. A watch companion is planned.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun AppUpdateCard(model: TrackerViewModel, exportBackup: () -> Unit, installUpdate: () -> Unit) {
    val update = model.availableUpdate
    val readyToInstall = model.updateBackupVerified && model.readyUpdateApk?.isFile == true
    val label = when {
        model.updateChecking -> "Checking…"
        model.updateDownloading -> "Downloading…"
        update == null -> "Check for updates"
        readyToInstall -> "Install update"
        model.updateBackupVerified -> "Download update"
        else -> "Update now"
    }
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("App updates", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif)
            val detail = when {
                update == null -> "Cyclekeep checks GitHub for releases when you open the app, at most once a day."
                model.developerMode -> "Exit developer mode to back up your personal history and update."
                readyToInstall -> "Android will ask you to approve the update. If Android asks you to allow installs from Cyclekeep, return here and tap Install update again."
                model.updateBackupVerified -> "Your backup is verified. Keep the file and any passphrase so you can restore after a reinstall."
                else -> "Save and verify a portable backup of your history before downloading the update."
            }
            if (update != null) Text("Cyclekeep v${update.version} is available", style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium)
            Button(
                onClick = {
                    when {
                        update == null -> model.checkForUpdates(manual = true)
                        readyToInstall -> installUpdate()
                        model.updateBackupVerified -> model.downloadUpdate()
                        else -> exportBackup()
                    }
                },
                enabled = !model.updateChecking && !model.updateDownloading &&
                    (update == null || (!model.busy && !model.developerMode)),
            ) { Text(label) }
        }
    }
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
    val labels = listOf("Today", "Cycles", "History", "Settings")
    val icons = listOf(Icons.Default.Home, Icons.Default.DateRange, Icons.AutoMirrored.Filled.List, Icons.Default.Settings)
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Box(Modifier.fillMaxWidth().navigationBarsPadding(), contentAlignment = Alignment.Center) {
            BoxWithConstraints(Modifier.widthIn(max = 660.dp).fillMaxWidth().height((70 + 20 * LocalDensity.current.fontScale).dp)) {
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
                            if (index == 2) Canvas(Modifier.size(22.dp).scale(scale)) {
                                drawCircle(tint, size.minDimension * 0.42f, style = Stroke(2.dp.toPx()))
                                drawLine(tint, center, Offset(center.x, size.height * 0.24f), 2.dp.toPx(), StrokeCap.Round)
                                drawLine(tint, center, Offset(size.width * 0.70f, size.height * 0.60f), 2.dp.toPx(), StrokeCap.Round)
                            } else Icon(icons[index], contentDescription = null, tint = tint, modifier = Modifier.size(22.dp).scale(scale))
                            Text(label, color = tint, style = MaterialTheme.typography.labelMedium)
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
private fun EntryDialog(initialDate: LocalDate, existing: DayEntry?, busy: Boolean, entries: List<DayEntry>, periodDays: Int, cycleDays: Int, developerMode: Boolean, onDismiss: () -> Unit, onSave: (DayEntry, Boolean) -> Unit, onDelete: (DayEntry) -> Unit, inline: Boolean = false) {
    val conflict = if (developerMode) null else CyclePattern.conflict(entries, initialDate, periodDays)
    val early = !developerMode && existing?.periodStart != true && CyclePattern.early(entries, initialDate, cycleDays)
    var detailsExpanded by rememberSaveable { mutableStateOf(!inline) }
    var earlyConfirmed by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf(existing?.phase) }
    var pain by remember { mutableStateOf(existing?.pain) }
    var painDuration by remember { mutableStateOf(existing?.painDuration) }
    var flow by remember { mutableStateOf(existing?.flow ?: Flow.UNKNOWN) }
    var started by remember { mutableStateOf(existing?.periodStart ?: false) }
    var symptoms by remember { mutableStateOf(existing?.symptoms ?: emptyList()) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    val form: @Composable () -> Unit = {
            Column(if (inline) Modifier else Modifier.heightIn(max = 570.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (!inline) Text(initialDate.format(fullDateFormat), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
                Text("Bleeding · optional", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Flow.entries.forEach { option -> FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = flow == option, onClick = { flow = option; if (option == Flow.NONE || option == Flow.SPOTTING) started = false }, label = { Text(option.label) }) }
                }
                if (flow == Flow.UNKNOWN || flow.isPeriod) {
                    if (conflict == null || existing?.periodStart == true) {
                        SettingSwitch("Period started this day", "Mark the first day once; bleeding details can be left unrecorded.", started, { started = it; earlyConfirmed = false })
                        if (started && early) SettingSwitch("A new period started early", "This is before the expected end of your current cycle. Confirm a genuinely new period, not another bleeding day.", earlyConfirmed, { earlyConfirmed = it })
                    } else Text("Period already started ${conflict.format(dayFormat)}. Log bleeding here, or edit that original start to correct its date.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
                }
                Text("Phase changed today?", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = phase == null, onClick = { phase = null }, label = { Text("No change") })
                    CyclePhase.entries.forEach { option ->
                        FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = phase == option, onClick = { phase = option }, label = { Text(option.display) })
                    }
                }
                Text("Mark a phase once; it fills calendar days until the next change. A period start begins menstruation. No change removes this day's phase marker. These are your labels, not predictions.", style = MaterialTheme.typography.bodySmall)
                if (inline) OutlinedButton(onClick = { detailsExpanded = !detailsExpanded }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) {
                    Text(if (detailsExpanded) "Hide optional details" else "Pain, symptoms & note")
                }
                if (detailsExpanded) {
                PainInput(pain, painDuration) { score, duration -> pain = score; painDuration = duration }
                Text("Anything to note? Optional", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    symptomOptions.forEach { symptom -> FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = symptom in symptoms, onClick = { symptoms = if (symptom in symptoms) symptoms - symptom else symptoms + symptom }, label = { Text(symptom) }) }
                }
                OutlinedTextField(note, onValueChange = { if (it.length <= 500) note = it }, label = { Text("A small note (optional)") }, minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth(), supportingText = { Text("${note.length}/500") })
                }
                if (existing != null && (!inline || detailsExpanded)) TextButton(onClick = { onDelete(existing) }, enabled = !busy) { Text("Delete entry", color = MaterialTheme.colorScheme.error) }
                if (!inline) Text("Saved on this device. Use Settings to keep an exported backup.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    val saveButton: @Composable () -> Unit = {
        Button(modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), onClick = { onSave(DayEntry(initialDate, flow, started, symptoms, note.trim(), phase, pain, painDuration), earlyConfirmed) }, enabled = !busy && (!started || !early || earlyConfirmed)) {
            Text(if (inline) "Save today" else "Save entry")
        }
    }
    if (inline) Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text(if (existing == null) "How are you today?" else "Your daily check-in", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            form()
            saveButton()
        }
    } else AlertDialog(onDismissRequest = onDismiss, title = { Text(if (existing == null) "Log your day" else "Revisit your day", fontFamily = FontFamily.Serif) },
        text = form, confirmButton = saveButton, dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
internal fun PasswordDialog(exporting: Boolean, onDismiss: () -> Unit, confirm: (CharArray) -> Unit) {
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (exporting) "Protect your backup" else "Unlock your backup", fontFamily = FontFamily.Serif) },
        text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text(if (exporting) "Use any passphrase, or leave both fields empty to export without a password. A backup without a password can be opened by anyone who has it." else "Enter the backup passphrase, or leave it empty for a backup made without a password. You’ll review the entries before restoring.")
            OutlinedTextField(password, onValueChange = { password = it }, label = { Text("Backup passphrase (optional)") }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false), singleLine = true)
            if (exporting) OutlinedTextField(repeat, onValueChange = { repeat = it }, label = { Text("Repeat passphrase") }, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, autoCorrectEnabled = false), singleLine = true)
            if (exporting && repeat.isNotEmpty() && password != repeat) Text("The passphrases do not match.", color = MaterialTheme.colorScheme.error)
        } },
        confirmButton = { Button(onClick = { val chars = password.toCharArray(); password = ""; repeat = ""; confirm(chars) }, enabled = if (exporting) password == repeat else true) { Text(if (exporting) "Choose backup location" else "Preview backup") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } })
}

@Composable
private fun ConfirmDialog(title: String, message: String, action: String, dismiss: () -> Unit, confirm: () -> Unit, enabled: Boolean = true) {
    AlertDialog(onDismissRequest = { if (enabled) dismiss() }, title = { Text(title, fontFamily = FontFamily.Serif) }, text = { Text(message) },
        confirmButton = { Button(onClick = confirm, enabled = enabled) { Text(action) } },
        dismissButton = { TextButton(onClick = dismiss, enabled = enabled) { Text("Cancel") } })
}

@Composable
private fun HistoryFilterMenu(label: String, options: List<Pair<String, String?>>, select: (String?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }) { Text("$label ▾") }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { (text, value) -> DropdownMenuItem(text = { Text(text) }, onClick = { select(value); expanded = false }) }
        }
    }
}
