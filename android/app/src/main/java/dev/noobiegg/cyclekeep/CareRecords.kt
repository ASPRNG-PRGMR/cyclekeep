package dev.noobiegg.cyclekeep

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.temporal.ChronoUnit
import java.util.UUID

enum class PainDuration(val label: String) {
    SHORT("Under an hour"), HOURS("1–6 hours"), MOST_DAY("6–24 hours"), ONGOING("More than a day")
}

data class PillPlan(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val start: LocalDate,
    val end: LocalDate,
    val time: LocalTime = LocalTime.of(9, 0),
    val takingDays: Int = 1,
    val breakDays: Int = 0,
    val instructions: String = "",
) {
    fun due(date: LocalDate): Boolean = date in start..end &&
        ChronoUnit.DAYS.between(start, date) % (takingDays + breakDays) < takingDays
    fun validate() {
        require(id.isNotBlank() && id.length <= 100 && name.isNotBlank() && name.length <= 80) { "Enter a pill name (up to 80 characters)." }
        require(start.year in 1900..9999 && end.year in 1900..9999 && end >= start) { "The end date must be on or after the start date." }
        require(takingDays in 1..365 && breakDays in 0..365) { "Use 1–365 taking days and 0–365 break days." }
        require(instructions.length <= 500 && time.second == 0 && time.nano == 0) { "Check the time and keep instructions under 500 characters." }
    }
}

enum class DoseStatus(val label: String) { TAKEN("Taken"), SKIPPED("Skipped") }
data class PillLog(val planId: String, val date: LocalDate, val status: DoseStatus)
data class Appointment(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val date: LocalDate,
    val time: LocalTime,
    val note: String = "",
    val completed: Boolean = false,
) {
    fun validate() {
        require(id.isNotBlank() && id.length <= 100 && title.isNotBlank() && title.length <= 80) { "Enter an appointment title (up to 80 characters)." }
        require(date.year in 1900..9999 && note.length <= 500 && time.second == 0 && time.nano == 0) { "Check the appointment date, time and note." }
    }
}

data class CareData(
    val plans: List<PillPlan> = emptyList(),
    val doses: List<PillLog> = emptyList(),
    val appointments: List<Appointment> = emptyList(),
) {
    fun validate(allowFutureDates: Boolean = false) {
        require(plans.size <= 200 && doses.size <= 20000 && appointments.size <= 1000) { "Care history exceeds this version’s limit." }
        plans.forEach { it.validate() }; appointments.forEach { it.validate() }
        require(plans.map { it.id }.distinct().size == plans.size && appointments.map { it.id }.distinct().size == appointments.size) { "Duplicate care items." }
        require(doses.map { it.planId to it.date }.distinct().size == doses.size) { "Duplicate pill logs." }
        require(doses.all { dose -> plans.any { it.id == dose.planId } && dose.date.year in 1900..9999 && (allowFutureDates || dose.date <= LocalDate.now()) }) { "Invalid pill log date or plan." }
    }

    fun json(): JSONObject = JSONObject()
        .put("plans", JSONArray(plans.map { JSONObject().put("id", it.id).put("name", it.name).put("start", it.start).put("end", it.end)
            .put("time", it.time).put("taking_days", it.takingDays).put("break_days", it.breakDays).put("instructions", it.instructions) }))
        .put("doses", JSONArray(doses.map { JSONObject().put("plan_id", it.planId).put("date", it.date).put("status", it.status.name) }))
        .put("appointments", JSONArray(appointments.map { JSONObject().put("id", it.id).put("title", it.title).put("date", it.date)
            .put("time", it.time).put("note", it.note).put("completed", it.completed) }))

    companion object {
        fun parse(json: JSONObject): CareData {
            fun <T> items(key: String, limit: Int, read: (JSONObject) -> T): List<T> {
                val array = json.getJSONArray(key)
                require(array.length() <= limit) { "Too many care items." }
                return (0 until array.length()).map { read(array.getJSONObject(it)) }
            }
            return CareData(
                items("plans", 200) { PillPlan(it.getString("id"), it.getString("name"), LocalDate.parse(it.getString("start")), LocalDate.parse(it.getString("end")), LocalTime.parse(it.getString("time")), it.wholeNumber("taking_days"), it.wholeNumber("break_days"), it.getString("instructions")) },
                items("doses", 20000) { PillLog(it.getString("plan_id"), LocalDate.parse(it.getString("date")), DoseStatus.valueOf(it.getString("status"))) },
                items("appointments", 1000) { Appointment(it.getString("id"), it.getString("title"), LocalDate.parse(it.getString("date")), LocalTime.parse(it.getString("time")), it.getString("note"), it.getBoolean("completed")) },
            )
        }
        fun samples(today: LocalDate = LocalDate.now()) = CareData(
            plans = listOf(PillPlan(id = "sample-pill", name = "Sample pill", start = today.minusDays(3), end = today.plusDays(30), instructions = "Fictional schedule for testing only.")),
            doses = listOf(PillLog("sample-pill", today.minusDays(1), DoseStatus.TAKEN)),
            appointments = listOf(Appointment(id = "sample-visit", title = "Sample check-up", date = today.plusDays(7), time = LocalTime.of(10, 30), note = "Discuss pain and bring cycle notes.")),
        )
    }
}

data class HistorySnapshot(val entries: List<DayEntry> = emptyList(), val care: CareData = CareData())

/** Reject fractional, overflowing or stringified numbers instead of silently truncating them. */
internal fun JSONObject.wholeNumber(key: String): Int {
    val value = get(key)
    require(value is Number) { "Expected a whole number for $key." }
    return value.toString().toIntOrNull() ?: throw IllegalArgumentException("Invalid whole number for $key.")
}
