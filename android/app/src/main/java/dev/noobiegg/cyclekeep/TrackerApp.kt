package dev.noobiegg.cyclekeep

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.hideFromAccessibility
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.LayoutDirection
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter

private val dayFormat = DateTimeFormatter.ofPattern("d MMM yyyy")
private val fullDateFormat = DateTimeFormatter.ofPattern("EEEE, d MMMM")
private val phonePreviewWidth = 431.dp
private val phonePreviewHeight = 934.dp
private val phonePreviewStatusBar = 36.7.dp
private val phonePreviewNavigationBar = 15.2.dp

private enum class TrackerTab(val label: String) {
    Cycles("Cycles"),
    History("History"),
    Care("Care"),
    Settings("Settings"),
}

@Composable
fun TrackerApp(model: TrackerViewModel) {
    val tablet = LocalConfiguration.current.smallestScreenWidthDp >= 600
    val density = LocalDensity.current
    // Fit the S24 FE viewport in both dimensions so tablet previews show the same part of the page.
    val baseScale = if (tablet) {
        val window = LocalWindowInfo.current.containerSize
        with(density) {
            minOf(window.width / phonePreviewWidth.toPx(), window.height / phonePreviewHeight.toPx())
        }
    } else {
        1f
    }
    val zoom = 0.9f * (model.displayZoom / 100f)
    val scale = baseScale * zoom
    val fontScale = if (tablet) 1f else density.fontScale
    val displayDensity = if (scale == 1f && fontScale == density.fontScale) density else
        Density(density.density * scale, fontScale)
    val previewPadding = if (tablet) {
        // The tablet's system bars occupy less of the window than the phone's.
        val extraTop = with(density) { phonePreviewStatusBar.toPx() * baseScale } -
            WindowInsets.statusBars.getTop(density)
        val extraBottom = with(density) { phonePreviewNavigationBar.toPx() * baseScale } -
            WindowInsets.navigationBars.getBottom(density)
        with(displayDensity) {
            PaddingValues(top = extraTop.coerceAtLeast(0f).toDp(), bottom = extraBottom.coerceAtLeast(0f).toDp())
        }
    } else {
        PaddingValues()
    }
    CompositionLocalProvider(LocalDensity provides displayDensity) {
        // Zoom the UI within the preview while keeping its physical width fixed.
        TrackerContent(model, if (tablet) phonePreviewWidth / zoom else 960.dp, previewPadding)
    }
}

@Composable
private fun TrackerContent(model: TrackerViewModel, contentWidth: Dp, previewPadding: PaddingValues) {
    var tab by key("trackerTab") { rememberSaveable { mutableStateOf(TrackerTab.Cycles) } }
    var careReturnTab by key("careReturnTab") { rememberSaveable { mutableStateOf(TrackerTab.Cycles) } }
    var showInfo by rememberSaveable { mutableStateOf(false) }
    var replayTour by rememberSaveable { mutableStateOf(false) }
    var logging by remember(model.developerMode) { mutableStateOf<LocalDate?>(null) }
    var selectedDate by rememberSaveable(model.today, model.developerMode) { mutableStateOf(model.today) }
    var checklistDate by rememberSaveable(model.developerMode) { mutableStateOf<LocalDate?>(null) }
    var editing by remember { mutableStateOf<LocalDate?>(null) }
    var suggestStart by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<DayEntry?>(null) }
    var passwordMode by remember { mutableStateOf<String?>(null) }
    var importUri by remember { mutableStateOf<Uri?>(null) }
    var csvConfirm by remember { mutableStateOf(false) }
    var undoConfirm by remember { mutableStateOf(false) }
    var dismissedUpdateVersion by rememberSaveable { mutableStateOf<String?>(null) }
    val showingSettings = tab == TrackerTab.Settings && !model.loadError
    val snackbar = remember { SnackbarHostState() }
    val export = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { model.writeExport(it) }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { model.writeExport(it) }
    val import = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) { importUri = it; passwordMode = "import" }
    }
    val firstTour = model.tourPending && !model.busy && !model.loadError && !model.developerMode &&
        !model.openCheckIn && model.updateStage == null && tab == TrackerTab.Cycles && editing == null && logging == null
    if (showInfo) {
        AboutCyclekeep(model.installedVersion(), close = { showInfo = false }, replay = {
            showInfo = false
            replayTour = true
        })
    }
    ReminderExampleDialog(model)
    // Finish any open editor or restore before changing its date or switching stores.
    val canOpenCheckIn = model.openCheckIn && !showInfo && !replayTour && !model.busy && !model.loadError &&
        logging == null && editing == null && deleteTarget == null && passwordMode == null && model.preview == null &&
        !csvConfirm && !undoConfirm && model.updateStage == null && model.example == null
    LaunchedEffect(canOpenCheckIn, model.developerMode) {
        if (canOpenCheckIn && !model.developerMode) {
            model.openCheckIn = false
            tab = TrackerTab.Cycles
            selectedDate = model.today
            suggestStart = true
            editing = model.today
        }
    }
    if (canOpenCheckIn && model.developerMode) {
        ConfirmDialog("Open personal check-in?", "Exit developer mode to review today’s personal entry.",
            "Exit and review", { model.openCheckIn = false }, { model.chooseDeveloperMode(false) }, !model.busy)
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
    BackHandler(enabled = (tab != TrackerTab.Cycles || logging != null) && editing == null) {
        logging = null
        tab = if (tab == TrackerTab.Care) careReturnTab else TrackerTab.Cycles
    }
    GuidedApp(firstTour || replayTour, model.reduceMotion, finish = {
        if (firstTour) model.finishTour()
        replayTour = false
    }) { step ->
        val visibleTab = when (step) {
            null -> tab
            TourStep.Search, TourStep.Care -> TrackerTab.History
            TourStep.Pattern, TourStep.Lengths -> TrackerTab.Care
            else -> TrackerTab.Cycles
        }
        val visibleDate = when (step) {
            null -> logging
            in TourStep.Start..TourStep.History -> model.today
            else -> null
        }
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbar) },
            bottomBar = {
                BubbleNavigation(
                    visibleTab, model.reduceMotion, barWidth = minOf(contentWidth, 660.dp),
                    bottomPadding = previewPadding.calculateBottomPadding(),
                ) { selected ->
                    logging = null
                    if (selected == TrackerTab.Care && tab != selected) {
                        careReturnTab = TrackerTab.Cycles
                        checklistDate = null
                    }
                    tab = selected
                }
            },
        ) { padding ->
            Box(Modifier.fillMaxSize().padding(padding).padding(top = previewPadding.calculateTopPadding()), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = contentWidth).fillMaxWidth().padding(horizontal = 16.dp)) {
                    CyclekeepHeader(model.developerMode) { showInfo = true }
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
                            ScreenTransition(TrackerScreen(visibleTab, visibleDate), model.reduceMotion) { screen ->
                                when (screen.tab) {
                                    TrackerTab.Cycles -> if (screen.logDate != null) {
                                        CheckInScreen(model, screen.logDate, { logging = null }, { deleteTarget = it }, { editing = it })
                                    } else {
                                        key(model.today, suggestStart) {
                                            CalendarScreen(model, if (step == null) selectedDate else model.today, select = { selectedDate = it }, edit = {
                                                snackbar.currentSnackbarData?.dismiss()
                                                logging = selectedDate
                                            }) {
                                                checklistDate = selectedDate
                                                careReturnTab = TrackerTab.Cycles
                                                tab = TrackerTab.Care
                                            }
                                        }
                                        CycleOutlook(model)
                                        CycleCard(model.entries, model.today, model.forecast)
                                        if (!model.developerMode && model.reminderPlan.enabled) ReminderSummary(model)
                                        RecentEntries(model.entries, model.today, model.busy) { editing = it }
                                    }
                                    TrackerTab.History -> HistoryScreen(model.entries, model.busy) { editing = it }
                                    TrackerTab.Care -> CareScreen(model, checklistDate ?: model.today)
                                    TrackerTab.Settings -> DataScreen(model, { passwordMode = "export" }, { import.launch(arrayOf("*/*")) },
                                        { csvConfirm = true }, { undoConfirm = true }, { checklistDate = null; careReturnTab = screen.tab; tab = TrackerTab.Care })
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    editing?.let { date ->
        EntryDialog(date, model.entries.find { it.date == date }, model.busy, model.entries, model.periodDays, model.cycleDays, model.developerMode,
            onDismiss = { editing = null; suggestStart = false },
            onSave = { entry, confirmed -> model.save(entry, confirmed) { editing = null; suggestStart = false } },
            onDelete = { deleteTarget = it; editing = null; suggestStart = false }, suggestStart = suggestStart)
    }
    deleteTarget?.let { target ->
        ConfirmDialog("Delete this entry?", "Remove the entry for ${target.date.format(dayFormat)}? Existing exported backups will still contain their old copies.", "Delete entry",
            { deleteTarget = null }, { model.delete(target) { if (logging == target.date) logging = null }; deleteTarget = null })
    }
    passwordMode?.let { mode ->
        PasswordDialog(mode != "import", onDismiss = { passwordMode = null; importUri = null }) { passphrase ->
            if (mode == "export") model.prepareExport("backup", passphrase)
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
    UpdateDialog(model)
    model.availableUpdate?.takeIf { it.version != dismissedUpdateVersion && !firstTour && !replayTour && !showingSettings && !model.developerMode && !model.loadError && model.updateStage == null &&
        passwordMode == null && model.preview == null && !csvConfirm && !undoConfirm && logging == null && editing == null && deleteTarget == null }?.let { update ->
        ConfirmDialog("Cyclekeep v${update.version} is available", "Open Settings to review the update and your backup options.", "Review update",
            { dismissedUpdateVersion = update.version }, { dismissedUpdateVersion = update.version; tab = TrackerTab.Settings })
    }
}

@Composable
private fun CyclekeepHeader(developerMode: Boolean, info: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth().padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CyclekeepLogo(50.dp)
        Box(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Icon(
                painterResource(R.drawable.cyclekeep_wordmark),
                contentDescription = "cyclekeep.",
                tint = colors.onBackground,
                modifier = Modifier.width(156.dp).aspectRatio(273f / 56f),
            )
        }
        if (developerMode) {
            Text("TEST", style = MaterialTheme.typography.labelMedium, color = colors.primary)
            Spacer(Modifier.width(8.dp))
        }
        OutlinedButton(onClick = info, contentPadding = PaddingValues(horizontal = 12.dp)) {
            Icon(Icons.Default.Info, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Info", style = MaterialTheme.typography.labelMedium)
        }
    }
}

private data class TrackerScreen(val tab: TrackerTab, val logDate: LocalDate? = null)

@Composable
private fun ScreenTransition(
    destination: TrackerScreen,
    reduceMotion: Boolean,
    content: @Composable (TrackerScreen) -> Unit,
) {
    val calendarScroll = rememberScrollState()
    val enterOffset = with(LocalDensity.current) { 24.dp.roundToPx() }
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
                val direction = layoutSign * when {
                    targetState.tab != initialState.tab -> targetState.tab.ordinal.compareTo(initialState.tab.ordinal)
                    targetState.logDate != null -> 1
                    else -> -1
                }
                val enter = fadeIn(tween(200, delayMillis = 45, easing = LinearOutSlowInEasing)) +
                    slideInHorizontally(tween(260, easing = LinearOutSlowInEasing)) { direction * enterOffset } +
                    scaleIn(initialScale = 0.96f, animationSpec = tween(260, easing = LinearOutSlowInEasing))
                val exit = fadeOut(tween(110, easing = LinearEasing)) +
                    slideOutHorizontally(tween(110, easing = FastOutSlowInEasing)) { -direction * exitOffset } +
                    scaleOut(targetScale = 0.97f, animationSpec = tween(110, easing = FastOutSlowInEasing))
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
        val scroll = when {
            // A newly opened form must not restore the previous editor’s scroll offset.
            screen.logDate != null -> remember { ScrollState(0) }
            screen.tab == TrackerTab.Cycles -> calendarScroll
            else -> rememberScrollState()
        }
        Column(
            Modifier.fillMaxSize().then(outgoingScreen).verticalScroll(scroll).padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) { content(screen) }
    }
}

@Composable
private fun PageTitle(title: String, eyebrow: String, subtitle: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(eyebrow.uppercase(), style = MaterialTheme.typography.labelSmall, letterSpacing = 1.2.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(title, style = MaterialTheme.typography.headlineMedium)
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable
private fun CheckInScreen(
    model: TrackerViewModel, date: LocalDate, close: () -> Unit, delete: (DayEntry) -> Unit, edit: (LocalDate) -> Unit,
) {
    val demo = LocalTour.current != null
    val entries = if (demo) emptyList() else model.entries
    val existing = entries.find { it.date == date }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = close) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Back to calendar") }
        Text(date.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy")), style = MaterialTheme.typography.titleMedium)
    }
    key(date, existing) {
        EntryDialog(date, existing, model.busy, entries, model.periodDays, model.cycleDays, model.developerMode,
            onDismiss = close, onSave = { entry, confirmed -> if (!demo) model.save(entry, confirmed, close) },
            onDelete = delete, inline = true, isToday = date == model.today, reduceMotion = model.reduceMotion)
    }
    CycleCard(model.entries, date, model.forecast.takeIf { date == model.today })
    WeekStrip(model, date, close, edit)
}

@Composable
private fun CycleOutlook(model: TrackerViewModel) {
    val today = model.today
    model.forecast?.nextStart?.let { estimate ->
        val remaining = estimate.toEpochDay() - today.toEpochDay()
        if (remaining in -2L..5L) {
            val title = when (remaining) {
                -2L, -1L -> "Has your period started?"
                0L -> "Your period may start today"
                1L -> "Your period may start tomorrow"
                else -> "Your period may start in about $remaining days"
            }
            InfoCard(title, "Estimated around ${estimate.format(dayFormat)}. Log the first day when it happens.")
        }
    }
}

@Composable
private fun CycleCard(entries: List<DayEntry>, today: LocalDate, forecast: PeriodForecast?) {
    val cycleDay = Records.cycleDay(entries, today)
    val lastStart = entries.lastOrNull { it.periodStart && it.date <= today }
    val primary = MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outlineVariant
    val fontScale = LocalDensity.current.fontScale
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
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
                if (forecast != null) ForecastDetails(forecast, today)
            }
        }
    }
}

@Composable
private fun ForecastDetails(forecast: PeriodForecast, today: LocalDate) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val estimate = forecast.nextStart
    if (estimate == null) {
        Text("BUILDING YOUR PATTERN", style = MaterialTheme.typography.labelSmall, color = muted)
        Text("${forecast.completed} of 4 completed cycles", style = MaterialTheme.typography.titleMedium)
        Text("Estimates appear after four recorded cycles.", style = MaterialTheme.typography.bodySmall, color = muted)
        return
    }
    Text("Next period estimated around ${estimate.format(dayFormat)}", style = MaterialTheme.typography.titleMedium)
    if (estimate < today) {
        Text("The estimated date has passed. Log the start when it happens.", style = MaterialTheme.typography.bodyMedium)
    }
    val basis = "Based on the median of your last ${minOf(6, forecast.completed)} cycles."
    val change = forecast.adjustment
    val explanation = if (change == 0L) basis else {
        val days = kotlin.math.abs(change)
        val unit = if (days == 1L) "day" else "days"
        val direction = if (change > 0) "later" else "earlier"
        "$basis Your recent pattern moved the estimate $days $unit $direction."
    }
    Text(explanation, style = MaterialTheme.typography.bodyMedium)
    val accuracy = forecast.recentMiss?.let { miss ->
        val days = miss.toString().removeSuffix(".0")
        val unit = if (miss == 1.0) "day" else "days"
        "Replaying your current logs, the last six estimates differed from recorded starts by about $days $unit (median)."
    } ?: "${forecast.completed} completed cycles recorded."
    Text("$accuracy Timing may vary. This does not predict ovulation.", style = MaterialTheme.typography.bodySmall, color = muted)
}

@Composable
private fun WeekStrip(model: TrackerViewModel, selected: LocalDate, calendar: () -> Unit, edit: (LocalDate) -> Unit) {
    val today = model.today
    val entries = model.entries
    val timeline = remember(entries) { PhaseTimeline(entries) }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
        Text(if (selected == today) "This week" else "Selected week", fontWeight = FontWeight.SemiBold)
        TextButton(onClick = calendar) { Text("View cycles") }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        val monday = selected.minusDays((selected.dayOfWeek.value - 1).toLong())
        repeat(7) { index ->
            val date = monday.plusDays(index.toLong())
            val entry = entries.find { it.date == date }
            val canEdit = !model.busy && date != selected && date.year in 1900..9999 && (model.developerMode || date <= today)
            Surface(Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable(enabled = canEdit) { edit(date) }
                .semantics { contentDescription = "${date.format(fullDateFormat)}, ${entry?.flow?.label ?: "not logged"}" },
                color = if (date == selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(date.dayOfWeek.name.take(1), style = MaterialTheme.typography.labelSmall)
                    Text(date.dayOfMonth.toString(), fontWeight = FontWeight.Medium)
                    Text(timeline.phaseOn(date)?.symbol ?: entry?.flow?.symbol?.takeIf(String::isNotEmpty) ?: " ", fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
private fun RecentEntries(entries: List<DayEntry>, today: LocalDate, busy: Boolean, edit: (LocalDate) -> Unit) {
    val timeline = remember(entries) { PhaseTimeline(entries) }
    val recent = entries.filter { it.date <= today }.sortedByDescending { it.date }.take(3)
    if (recent.isEmpty()) return
    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Recent check-ins", style = MaterialTheme.typography.titleMedium)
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
    OutlinedTextField(query, onValueChange = { query = it }, label = { Text("Search notes or symptoms") }, singleLine = true, modifier = Modifier.fillMaxWidth().tourTarget(TourStep.Search))
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        HistoryFilterMenu(flowName?.let { Flow.valueOf(it).label } ?: "All flow", listOf("All flow" to null) + Flow.entries.map { it.label to it.name }) { flowName = it }
        HistoryFilterMenu(phaseName?.let { CyclePhase.valueOf(it).display } ?: "All phases", listOf("All phases" to null) + CyclePhase.entries.map { it.display to it.name }) { phaseName = it }
        FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = startsOnly, onClick = { startsOnly = !startsOnly }, label = { Text("Period starts") })
        FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = painOnly, onClick = { painOnly = !painOnly }, label = { Text("With pain") })
        if (query.isNotBlank() || flowName != null || phaseName != null || startsOnly || painOnly) TextButton(onClick = { query = ""; flowName = null; phaseName = null; startsOnly = false; painOnly = false }) { Text("Clear filters") }
    }
    Text("${filtered.size} of ${entries.size} days", style = MaterialTheme.typography.labelMedium)
    if (filtered.isEmpty() && entries.isNotEmpty()) InfoCard("No matching days", "Try another filter or clear filters to see all entries.")
    if (entries.isEmpty()) InfoCard("Your history starts here.", "Select a day in Cycles. You can include past dates you remember.")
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DataScreen(model: TrackerViewModel, backup: () -> Unit, restore: () -> Unit, csv: () -> Unit, undo: () -> Unit, care: () -> Unit) {
    Text("Settings", style = MaterialTheme.typography.headlineMedium)
    if (model.developerMode) DeveloperOptions(model)
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Text("Make it yours", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("System", "Light", "Dark").forEach { choice -> FilterChip(modifier = Modifier.heightIn(min = 48.dp), selected = model.theme == choice, onClick = { model.chooseTheme(choice) }, label = { Text(choice) }) }
            }
            Text("Display zoom", style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                displayZoomOptions.forEach { percent ->
                    FilterChip(
                        selected = model.displayZoom == percent,
                        onClick = { model.chooseDisplayZoom(percent) },
                        label = { Text("$percent%") },
                        modifier = Modifier.heightIn(min = 48.dp),
                    )
                }
            }
            SettingSwitch("Reduce motion", "System animation preferences also apply.", model.reduceMotion, change = model::setMotion)
            SettingSwitch("Allow screenshots", "Off by default, including the recent-apps preview.", model.allowScreenshots, change = model::setScreenshots)
        }
    }
    AppUpdateCard(model)
    if (!model.developerMode) ReminderSettings(model)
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
    OutlinedButton(onClick = care, modifier = Modifier.fillMaxWidth()) { Text("Care & plans") }
    Text("Cyclekeep · private, on this device\nFor personal reference, not diagnosis or contraception. Keep a backup file outside your phone. A watch companion is planned.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (!model.developerMode) DeveloperOptions(model)
}

@Composable
private fun DeveloperOptions(model: TrackerViewModel) {
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SettingSwitch("Developer mode", "Separate test history for logging, exports and restore. Exit to return to your own history.", model.developerMode) { model.chooseDeveloperMode(it) }
            if (model.developerMode) {
                DeveloperReminderTests(model)
                HorizontalDivider()
                SettingSwitch("Learn from test cycles",
                    "Sandbox only. Compare a small on-device model with the median. It can adjust the estimate in Cycles by up to four days after 14 completed cycles.",
                    model.learnPattern, change = model::chooseLearning)
                OutlinedButton(onClick = model::loadForecastSamples, enabled = !model.busy) {
                    Text("Replace test history with 20 alternating cycles")
                }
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
}

@Composable
private fun AppUpdateCard(model: TrackerViewModel) {
    val update = model.availableUpdate
    val label = when {
        model.updateChecking -> "Checking…"
        update == null -> "Check for updates"
        else -> "Update now"
    }
    Surface(shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("App updates", style = MaterialTheme.typography.titleLarge, fontFamily = FontFamily.Serif)
            val detail = when {
                update == null -> "Cyclekeep checks GitHub daily when you open the app. You can check again anytime."
                model.developerMode -> "Exit developer mode to update Cyclekeep."
                else -> "Cyclekeep checks for the latest release before you review the update and backup options."
            }
            if (update != null) Text("Cyclekeep v${update.version} is available", style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium)
            Button(
                onClick = { model.checkForUpdates(manual = true) },
                enabled = !model.updateChecking && model.updateStage == null &&
                    (update == null || (!model.busy && !model.developerMode)),
            ) { Text(label) }
        }
    }
}

@Composable
internal fun SettingSwitch(title: String, subtitle: String, value: Boolean, modifier: Modifier = Modifier, change: (Boolean) -> Unit) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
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
private fun BubbleNavigation(selected: TrackerTab, reduceMotion: Boolean, barWidth: Dp, bottomPadding: Dp, select: (TrackerTab) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Box(Modifier.fillMaxWidth().navigationBarsPadding().padding(bottom = bottomPadding), contentAlignment = Alignment.Center) {
            BoxWithConstraints(Modifier.widthIn(max = barWidth).fillMaxWidth().height((70 + 20 * LocalDensity.current.fontScale).dp)) {
                val tabWidth = maxWidth / TrackerTab.entries.size
                val width = minOf(66.dp, tabWidth)
                val target = selected.ordinal.toFloat()
                var position by remember { mutableFloatStateOf(target) }
                var stretch by remember { mutableFloatStateOf(0f) }
                LaunchedEffect(target, reduceMotion) {
                    val start = position
                    val initialStretch = stretch
                    if (reduceMotion || start == target) {
                        position = target
                        stretch = 0f
                    } else {
                        // Keep the pill deformation in sync even across skipped tabs or a reversal.
                        animate(0f, 1f, animationSpec = tween(250)) { t, _ ->
                            position = start + (target - start) * t
                            stretch = maxOf(initialStretch * (1f - t), 4f * t * (1f - t))
                        }
                    }
                }
                Box(Modifier.offset {
                    val x = tabWidth * (position + 0.5f) - width / 2
                    IntOffset(x.roundToPx(), 7.dp.roundToPx())
                }.graphicsLayer {
                    scaleX = 1f + 0.18f * stretch
                    scaleY = 1f - 0.12f * stretch
                }.testTag("navigation-pill")
                    .size(width, 38.dp).clip(RoundedCornerShape(14.dp)).background(MaterialTheme.colorScheme.primaryContainer))
                Row(Modifier.fillMaxSize().selectableGroup()) {
                    TrackerTab.entries.forEach { tab ->
                        val interaction = remember { MutableInteractionSource() }
                        val active = selected == tab
                        val scale by animateFloatAsState(if (active) 1.08f else 1f, if (reduceMotion) snap() else tween(200), label = "nav icon")
                        val tint by animateColorAsState(if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant, if (reduceMotion) snap() else tween(200), label = "nav tint")
                        Column(
                            Modifier.weight(1f).fillMaxHeight().then(when (tab) {
                                TrackerTab.History -> Modifier.tourTarget(TourStep.History)
                                TrackerTab.Care -> Modifier.tourTarget(TourStep.Care)
                                else -> Modifier
                            }).clip(RoundedCornerShape(14.dp))
                                .selectable(active, interaction, indication = null, role = Role.Tab) { select(tab) }
                                .pressScale(interaction, reduceMotion).padding(top = 15.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(11.dp),
                        ) {
                            val iconModifier = Modifier.size(22.dp).scale(scale)
                            when (tab) {
                                TrackerTab.Cycles -> Icon(Icons.Default.DateRange, null, iconModifier, tint)
                                TrackerTab.History -> Canvas(iconModifier) {
                                    drawCircle(tint, size.minDimension * 0.42f, style = Stroke(2.dp.toPx()))
                                    drawLine(tint, center, Offset(center.x, size.height * 0.24f), 2.dp.toPx(), StrokeCap.Round)
                                    drawLine(tint, center, Offset(size.width * 0.70f, size.height * 0.60f), 2.dp.toPx(), StrokeCap.Round)
                                }
                                TrackerTab.Care -> Icon(painterResource(R.drawable.ic_care), null, iconModifier, tint)
                                TrackerTab.Settings -> Icon(Icons.Default.Settings, null, iconModifier, tint)
                            }
                            Text(tab.label, color = tint, style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center)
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

@Composable
private fun <T> OptionGrid(
    options: List<T>, label: (T) -> String, selected: (T) -> Boolean, choose: (T) -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 280.dp * LocalDensity.current.fontScale) 2 else 1
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.chunked(columns).forEach { row ->
                Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { option ->
                        FilterChip(
                            selected = selected(option), onClick = { choose(option) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).fillMaxHeight(),
                            shape = RoundedCornerShape(14.dp),
                            label = { Text(label(option), Modifier.fillMaxWidth(), style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Center) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EntryDialog(
    initialDate: LocalDate, existing: DayEntry?, busy: Boolean, entries: List<DayEntry>, periodDays: Int, cycleDays: Int,
    developerMode: Boolean, onDismiss: () -> Unit, onSave: (DayEntry, Boolean) -> Unit, onDelete: (DayEntry) -> Unit,
    inline: Boolean = false, suggestStart: Boolean = false, isToday: Boolean = false, reduceMotion: Boolean = false,
) {
    val conflict = if (developerMode) null else CyclePattern.conflict(entries, initialDate, periodDays)
    val early = !developerMode && existing?.periodStart != true && CyclePattern.early(entries, initialDate, cycleDays)
    val tourStep = LocalTour.current?.step
    var detailsExpanded by remember { mutableStateOf(!inline) }
    var earlyConfirmed by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf(existing?.phase) }
    var pain by remember { mutableStateOf(existing?.pain) }
    var painDuration by remember { mutableStateOf(existing?.painDuration) }
    var flow by remember { mutableStateOf(existing?.flow ?: Flow.UNKNOWN) }
    var started by remember {
        mutableStateOf(existing?.periodStart == true ||
            (suggestStart && conflict == null && (flow == Flow.UNKNOWN || flow.isPeriod)))
    }
    var symptoms by remember { mutableStateOf(existing?.symptoms ?: emptyList()) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    val form: @Composable () -> Unit = {
        Column(if (inline) Modifier else Modifier.heightIn(max = 570.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (!inline) Text(initialDate.format(fullDateFormat), color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
            Text("Bleeding · optional", style = MaterialTheme.typography.titleSmall)
            OptionGrid(Flow.entries, { it.label }, { flow == it }) { option ->
                flow = option
                if (option == Flow.NONE || option == Flow.SPOTTING) {
                    started = false
                    earlyConfirmed = false
                }
            }
            if (flow == Flow.UNKNOWN || flow.isPeriod) {
                if (conflict == null || existing?.periodStart == true) {
                    SettingSwitch("Period started this day", "Mark the first day once. You can leave bleeding unrecorded.",
                        started || tourStep == TourStep.Details || tourStep == TourStep.Save, Modifier.tourTarget(TourStep.Start)) { started = it; earlyConfirmed = false }
                    if (started && early) SettingSwitch("A new period started early",
                        "This is before the expected end of your current cycle. Confirm a genuinely new period, not another bleeding day.",
                        earlyConfirmed) { earlyConfirmed = it }
                } else Text("Period already started ${conflict.format(dayFormat)}. Log bleeding here, or edit that original start to correct its date.",
                    style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
            }
            HorizontalDivider()
            Text("Phase change", style = MaterialTheme.typography.titleSmall)
            OptionGrid(CyclePhase.entries + null, { it?.display ?: "No change" }, { phase == it }) { phase = it }
            Text("Your phase carries forward until the next change or period start. Choose No change to remove this day’s marker.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (inline) OutlinedButton(onClick = { detailsExpanded = !detailsExpanded }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).tourTarget(TourStep.Details)) {
                Text(if (detailsExpanded) "Hide optional details" else "Pain, symptoms & note")
            }
            AnimatedVisibility(detailsExpanded,
                enter = if (reduceMotion) EnterTransition.None else expandVertically(tween(240), expandFrom = Alignment.Top) + fadeIn(),
                exit = if (reduceMotion) ExitTransition.None else shrinkVertically(tween(180), shrinkTowards = Alignment.Top) + fadeOut()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    PainInput(pain, painDuration) { score, duration -> pain = score; painDuration = duration }
                    HorizontalDivider()
                    Text("Symptoms · optional", style = MaterialTheme.typography.titleSmall)
                    OptionGrid(symptomOptions, { it }, { it in symptoms }) { symptom ->
                        symptoms = if (symptom in symptoms) symptoms - symptom else symptoms + symptom
                    }
                    OutlinedTextField(note, onValueChange = { if (it.length <= 500) note = it }, label = { Text("A small note (optional)") },
                        minLines = 2, maxLines = 4, modifier = Modifier.fillMaxWidth(), supportingText = { Text("${note.length}/500") })
                }
            }
            if (existing != null) TextButton(onClick = { onDelete(existing) }, enabled = !busy) {
                Text("Delete entry", color = MaterialTheme.colorScheme.error)
            }
            if (!inline) Text("Saved on this device. Use Settings to keep an exported backup.", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    val saveButton: @Composable () -> Unit = {
        Button(modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).tourTarget(TourStep.Save), onClick = { onSave(DayEntry(initialDate, flow, started, symptoms, note.trim(), phase, pain, painDuration), earlyConfirmed) }, enabled = !busy && (!started || !early || earlyConfirmed)) {
            Text(if (isToday) "Save today" else "Save entry")
        }
    }
    if (inline) Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Text(when {
                existing != null -> "Your daily check-in"
                isToday -> "How are you today?"
                initialDate < LocalDate.now() -> "How was your day?"
                else -> "Daily check-in"
            }, style = MaterialTheme.typography.headlineMedium)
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
