package dev.noobiegg.cyclekeep

import android.app.DatePickerDialog
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.sp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

private val careDateFormat = DateTimeFormatter.ofPattern("d MMM yyyy")
private val careTimeFormat = DateTimeFormatter.ofPattern("HH:mm")

@Composable
internal fun CareCard(title: String, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            content()
        }
    }
}

@Composable
private fun CareSummary(model: TrackerViewModel) {
    val today = LocalDate.now()
    val due = model.care.plans.filter { it.due(today) }
    val recorded = due.count { plan -> model.care.doses.any { it.planId == plan.id && it.date == today } }
    val visit = model.care.appointments.filter { !it.completed && it.date >= today }.minWithOrNull(compareBy({ it.date }, { it.time }))
    CareCard("A little care, day by day") {
        Text(if (due.isEmpty()) "Pill checklists, appointments and simple care guides, in one place." else "${due.size - recorded} of ${due.size} pill check-ins left today.")
        visit?.let { Text("Next visit · ${it.date.format(careDateFormat)} at ${it.time.format(careTimeFormat)}", style = MaterialTheme.typography.bodyMedium) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun CareScreen(model: TrackerViewModel, initialDate: LocalDate) {
    var selectedSection by rememberSaveable { mutableIntStateOf(0) }
    val section = if (LocalTour.current?.step == TourStep.Lengths) 3 else selectedSection
    var dateText by rememberSaveable(initialDate) { mutableStateOf(initialDate.toString()) }
    val date = LocalDate.parse(dateText)
    var editingPlan by remember { mutableStateOf<PillPlan?>(null) }
    var addPlan by remember { mutableStateOf(false) }
    var editingVisit by remember { mutableStateOf<Appointment?>(null) }
    var addVisit by remember { mutableStateOf(false) }
    var deletePlan by remember { mutableStateOf<PillPlan?>(null) }
    var deleteVisit by remember { mutableStateOf<Appointment?>(null) }
    Text("Care & plans", style = MaterialTheme.typography.headlineMedium)
    Text("Your pace. Your notes. Saved privately on this device.")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        listOf("💊 Pills", "🩺 Visits", "🌷 Guides", "Your pattern").forEachIndexed { index, title ->
            FilterChip(selected = section == index, onClick = { selectedSection = index }, label = { Text(title) },
                modifier = Modifier.heightIn(min = 48.dp).then(if (index == 3) Modifier.tourTarget(TourStep.Pattern) else Modifier))
        }
    }
    if (section != 3) CareSummary(model)
    when (section) {
        0 -> {
            DateButton("Checklist day", date, { dateText = it.toString() }, pastOnly = !model.developerMode)
            Text("A checklist for your prescribed schedule. Times are reference notes; this version does not send reminders.", style = MaterialTheme.typography.bodyMedium)
            Button(onClick = { addPlan = true }, enabled = !model.busy, modifier = Modifier.fillMaxWidth()) { Text("Add pill plan") }
            if (model.care.plans.isEmpty()) CareCard("Start with your prescription") {
                Text("Choose your own start and end dates. For a daily plan, use zero break days. Only add planned breaks if they are part of your prescribed schedule.")
            }
            model.care.plans.sortedWith(compareBy({ !it.due(date) }, { it.time }, { it.name })).forEach { plan ->
                val log = model.care.doses.find { it.planId == plan.id && it.date == date }
                CareCard(plan.name) {
                    Text("${plan.start.format(careDateFormat)} – ${plan.end.format(careDateFormat)}")
                    Text("${plan.time.format(careTimeFormat)} · " + if (plan.breakDays == 0) "Every day" else "${plan.takingDays} taking days / ${plan.breakDays} break days, repeating")
                    if (plan.instructions.isNotBlank()) Text(plan.instructions)
                    Text(if (plan.due(date)) "Scheduled this day · ${log?.status?.label ?: "Not recorded"}" else "Not scheduled this day" + (log?.let { " · previously recorded ${it.status.label.lowercase()}" } ?: ""), color = MaterialTheme.colorScheme.primary)
                    if (date > model.today && !model.developerMode && plan.due(date)) {
                        Text("You can log this dose on the scheduled day.", style = MaterialTheme.typography.bodySmall)
                    } else if (plan.due(date) || log != null) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DoseStatus.entries.forEach { status ->
                                FilterChip(selected = log?.status == status, enabled = !model.busy, onClick = { model.logDose(plan, date, if (log?.status == status) null else status) }, label = { Text(status.label) }, modifier = Modifier.heightIn(min = 48.dp))
                            }
                            if (log != null) TextButton(onClick = { model.logDose(plan, date, null) }, enabled = !model.busy) { Text("Clear log") }
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        TextButton(onClick = { editingPlan = plan }, enabled = !model.busy) { Text("Edit plan") }
                        TextButton(onClick = { deletePlan = plan }, enabled = !model.busy) { Text("Delete plan", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
        1 -> {
            Text("Keep dates and questions handy. Add a visit after arranging it with your clinic. No booking or background alerts.")
            Button(onClick = { addVisit = true }, enabled = !model.busy, modifier = Modifier.fillMaxWidth()) { Text("Add appointment") }
            if (model.care.appointments.isEmpty()) CareCard("Prepare for your next visit") { Text("Add the date, time, clinic and anything you want to ask. You can keep past appointments here too.") }
            model.care.appointments.sortedWith(compareBy<Appointment> { it.completed || it.date < LocalDate.now() }.thenBy { it.date }.thenBy { it.time }).forEach { visit ->
                CareCard(visit.title) {
                    Text("${visit.date.format(careDateFormat)} · ${visit.time.format(careTimeFormat)}")
                    Text(if (visit.completed) "Completed" else if (visit.date < LocalDate.now()) "Past visit · not marked complete" else "Planned visit", color = MaterialTheme.colorScheme.primary)
                    if (visit.note.isNotBlank()) Text(visit.note)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { model.saveCare(model.care.copy(appointments = model.care.appointments.map { if (it.id == visit.id) it.copy(completed = !it.completed) else it })) }, enabled = !model.busy) { Text(if (visit.completed) "Mark planned" else "Mark complete") }
                        TextButton(onClick = { editingVisit = visit }, enabled = !model.busy) { Text("Edit visit") }
                        TextButton(onClick = { deleteVisit = visit }, enabled = !model.busy) { Text("Delete visit", color = MaterialTheme.colorScheme.error) }
                    }
                }
            }
        }
        2 -> CareGuide()
        3 -> CareCard("Cycle and period lengths") {
            Column(Modifier.tourTarget(TourStep.Lengths)) {
                NumberPreference("Usual period length", model.periodDays, 1..14, model::choosePeriodDays)
                NumberPreference("Usual cycle length", model.cycleDays, 15..90, model::chooseCycleDays)
            }
            Text("Period length marks expected days without filling in bleeding records. Cycle length helps catch accidental starts until four completed cycles are available.", style = MaterialTheme.typography.bodySmall)
        }
    }
    if (addPlan || editingPlan != null) PillPlanDialog(editingPlan, model.busy, model.reduceMotion, { addPlan = false; editingPlan = null }) { next ->
        model.saveCare(model.care.copy(plans = model.care.plans.filterNot { it.id == next.id } + next)) { addPlan = false; editingPlan = null }
    }
    if (addVisit || editingVisit != null) AppointmentDialog(editingVisit, model.busy, model.reduceMotion, { addVisit = false; editingVisit = null }) { next ->
        model.saveCare(model.care.copy(appointments = model.care.appointments.filterNot { it.id == next.id } + next)) { addVisit = false; editingVisit = null }
    }
    deletePlan?.let { plan -> CareDeleteDialog("Delete ${plan.name}?", "This also removes its taken/skipped history. Exported backups are unchanged.", model.busy, { deletePlan = null }) {
        model.saveCare(model.care.copy(plans = model.care.plans.filterNot { it.id == plan.id }, doses = model.care.doses.filterNot { it.planId == plan.id })) { deletePlan = null }
    } }
    deleteVisit?.let { visit -> CareDeleteDialog("Delete this appointment?", "Remove ${visit.title} and its notes from this device?", model.busy, { deleteVisit = null }) {
        model.saveCare(model.care.copy(appointments = model.care.appointments.filterNot { it.id == visit.id })) { deleteVisit = null }
    } }
}

@Composable
private fun CareDeleteDialog(title: String, message: String, busy: Boolean, dismiss: () -> Unit, confirm: () -> Unit) {
    AlertDialog(onDismissRequest = { if (!busy) dismiss() }, title = { Text(title) }, text = { Text(message) }, confirmButton = { Button(onClick = confirm, enabled = !busy) { Text("Delete") } }, dismissButton = { TextButton(onClick = dismiss, enabled = !busy) { Text("Cancel") } })
}

@Composable
private fun DateButton(label: String, date: LocalDate, change: (LocalDate) -> Unit, pastOnly: Boolean = false) {
    val context = LocalContext.current
    OutlinedButton(onClick = {
        DatePickerDialog(context, { _, year, month, day -> change(LocalDate.of(year, month + 1, day)) }, date.year, date.monthValue - 1, date.dayOfMonth).apply {
            datePicker.minDate = LocalDate.of(1900, 1, 1).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
            datePicker.maxDate = (if (pastOnly) LocalDate.now() else LocalDate.of(9999, 12, 31)).atStartOfDay(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
        }.show()
    }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("$label · ${date.format(careDateFormat)}") }
}

@Composable
private fun PillPlanDialog(existing: PillPlan?, busy: Boolean, reduceMotion: Boolean, dismiss: () -> Unit, save: (PillPlan) -> Unit) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var start by remember { mutableStateOf(existing?.start ?: LocalDate.now()) }
    var end by remember { mutableStateOf(existing?.end ?: LocalDate.now()) }
    var time by remember { mutableStateOf(existing?.time ?: LocalTime.of(9, 0)) }
    var taking by remember { mutableStateOf(existing?.takingDays?.toString() ?: "1") }
    var breaks by remember { mutableStateOf(existing?.breakDays?.toString() ?: "0") }
    var note by remember { mutableStateOf(existing?.instructions ?: "") }
    var error by remember { mutableStateOf<String?>(null) }
    AlertDialog(onDismissRequest = { if (!busy) dismiss() }, title = { Text(if (existing == null) "Your pill plan" else "Edit pill plan") }, text = {
        Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Copy your clinician’s schedule. No dose recommendations or missed-pill advice are generated.")
            OutlinedTextField(name, { if (it.length <= 80) name = it }, label = { Text("Pill name") }, modifier = Modifier.fillMaxWidth())
            DateButton("Start", start, { start = it })
            DateButton("End (inclusive)", end, { end = it })
            TimeButton("Pill time", time, reduceMotion) { time = it }
            OutlinedTextField(taking, { taking = it.take(3) }, label = { Text("Taking days per repeat") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            OutlinedTextField(breaks, { breaks = it.take(3) }, label = { Text("Break days per repeat") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), supportingText = { Text("0 means daily, with no planned breaks.") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(note, { if (it.length <= 500) note = it }, label = { Text("Prescribed instructions (optional)") }, modifier = Modifier.fillMaxWidth())
            if (existing != null) Text("Existing taken/skipped logs are kept when you change a schedule.", style = MaterialTheme.typography.bodySmall)
            error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
        }
    }, confirmButton = { Button(enabled = !busy, onClick = {
        try {
            val next = PillPlan(id = existing?.id ?: java.util.UUID.randomUUID().toString(), name = name.trim(), start = start, end = end,
                time = time, takingDays = taking.toInt(), breakDays = breaks.toInt(), instructions = note.trim())
            next.validate(); save(next)
        } catch (_: Exception) { error = "Check the name, date order, taking days (1–365) and break days (0–365)." }
    }) { Text("Save plan") } }, dismissButton = { TextButton(onClick = dismiss, enabled = !busy) { Text("Cancel") } })
}

@Composable
private fun TimeButton(label: String, time: LocalTime, reduceMotion: Boolean, select: (LocalTime) -> Unit) {
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    OutlinedButton(
        onClick = { pickingTime = true },
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
    ) { Text("$label · ${time.format(careTimeFormat)}") }
    if (pickingTime) CareTimeDialog(label, time, reduceMotion, dismiss = { pickingTime = false }) {
        select(it)
        pickingTime = false
    }
}

@Composable
private fun AppointmentDialog(existing: Appointment?, busy: Boolean, reduceMotion: Boolean, dismiss: () -> Unit, save: (Appointment) -> Unit) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var date by remember { mutableStateOf(existing?.date ?: LocalDate.now()) }
    var time by remember { mutableStateOf(existing?.time ?: LocalTime.of(9, 0)) }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var error by remember { mutableStateOf(false) }
    AlertDialog(onDismissRequest = { if (!busy) dismiss() }, title = { Text(if (existing == null) "Plan a visit" else "Edit appointment") }, text = {
        Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedTextField(title, { if (it.length <= 80) title = it }, label = { Text("Doctor or clinic") }, modifier = Modifier.fillMaxWidth())
            DateButton("Visit date", date, { date = it })
            TimeButton("Visit time", time, reduceMotion) { time = it }
            OutlinedTextField(note, { if (it.length <= 500) note = it }, label = { Text("Questions, place or notes") }, minLines = 3, modifier = Modifier.fillMaxWidth())
            if (error) Text("Enter a doctor or clinic name.", color = MaterialTheme.colorScheme.error)
        }
    }, confirmButton = { Button(enabled = !busy, onClick = {
        try {
            val next = Appointment(existing?.id ?: java.util.UUID.randomUUID().toString(), title.trim(), date, time, note.trim(), existing?.completed ?: false)
            next.validate(); save(next)
        } catch (_: Exception) { error = true }
    }) { Text("Save appointment") } }, dismissButton = { TextButton(onClick = dismiss, enabled = !busy) { Text("Cancel") } })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PainInput(pain: Int?, duration: PainDuration?, change: (Int?, PainDuration?) -> Unit) {
    Text("Pain · optional", style = MaterialTheme.typography.labelLarge)
    Text("${pain?.let { "$it / 10" } ?: "Not recorded"} · 0 is no pain, 10 is the worst you can imagine.", style = MaterialTheme.typography.bodyMedium)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        FilterChip(selected = pain == null, onClick = { change(null, null) }, label = { Text("Not recorded") }, modifier = Modifier.heightIn(min = 48.dp))
        (0..10).forEach { score -> FilterChip(selected = pain == score, onClick = { change(score, if (score == 0) null else duration) }, label = { Text(score.toString()) }, modifier = Modifier.sizeIn(minWidth = 48.dp, minHeight = 48.dp)) }
    }
    if (pain != null && pain > 0) {
        Text("How long has it lasted?", style = MaterialTheme.typography.labelLarge)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PainDuration.entries.forEach { option -> FilterChip(selected = duration == option, onClick = { change(pain, if (duration == option) null else option) }, label = { Text(option.label) }, modifier = Modifier.heightIn(min = 48.dp)) }
        }
        if (pain >= 7 || duration == PainDuration.ONGOING) Text(painAdvice, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun NumberPreference(title: String, value: Int, range: IntRange, change: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, Modifier.weight(1f))
        IconButton(onClick = { change(value - 1) }, enabled = value > range.first) {
            Text("−", modifier = Modifier.semantics { contentDescription = "Decrease $title" }, fontSize = 24.sp)
        }
        Text("$value d", style = MaterialTheme.typography.labelLarge)
        IconButton(onClick = { change(value + 1) }, enabled = value < range.last) {
            Icon(Icons.Default.Add, "Increase $title")
        }
    }
}
