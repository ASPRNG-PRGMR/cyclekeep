package dev.noobiegg.cyclekeep

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class Flow(val label: String, val symbol: String) {
    NONE("No bleeding", "○"), SPOTTING("Spotting", "·"), LIGHT("Light", "🩸"),
    MEDIUM("Medium", "🩸"), HEAVY("Heavy", "🩸");
    val isPeriod: Boolean get() = this in listOf(LIGHT, MEDIUM, HEAVY)
}

enum class CyclePhase(val label: String, val symbol: String) {
    MENSTRUATION("Menstruation", "🩸"), FOLLICULAR("Follicular", "🌱"),
    OVULATION("Ovulation", "🌼"), LUTEAL("Luteal", "🍃");
    val display: String get() = "$symbol $label"
}

val symptomOptions = listOf("Cramps", "Headache", "Low energy", "Bloating", "Tender breasts", "Backache")

data class DayEntry(
    val date: LocalDate,
    val flow: Flow,
    val periodStart: Boolean = false,
    val symptoms: List<String> = emptyList(),
    val note: String = "",
    val phase: CyclePhase? = null,
) {
    fun validate(today: LocalDate = LocalDate.now(), allowFutureDates: Boolean = false): DayEntry {
        require((allowFutureDates || !date.isAfter(today)) && date.year in 1900..9999) { "Choose a supported date (1900–9999); future dates require developer mode." }
        require(!periodStart || flow.isPeriod) { "A period start needs light, medium, or heavy bleeding." }
        require(note.length <= 500) { "Keep notes to 500 characters or fewer." }
        require(symptoms.size <= symptomOptions.size && symptoms.distinct().size == symptoms.size && symptoms.all { it in symptomOptions }) {
            "This entry contains unsupported symptoms."
        }
        return this
    }
}

object Records {
    const val MAX_BYTES = 8 * 1024 * 1024
    const val MAX_ENTRIES = 10000

    fun encode(entries: List<DayEntry>, allowFutureDates: Boolean = false): ByteArray {
        require(entries.size <= MAX_ENTRIES) { "This version supports up to 10,000 entries." }
        require(entries.map { it.date }.distinct().size == entries.size) { "Duplicate dates are not supported." }
        val items = JSONArray()
        entries.sortedBy { it.date }.forEach { entry ->
            entry.validate(allowFutureDates = allowFutureDates)
            items.put(JSONObject().put("date", entry.date.toString()).put("flow", entry.flow.name)
                .put("period_start", entry.periodStart).put("symptoms", JSONArray(entry.symptoms)).put("note", entry.note).put("phase", entry.phase?.name ?: JSONObject.NULL))
        }
        val bytes = JSONObject().put("format", "cyclekeep").put("version", 2).put("records", items).toString(2).toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX_BYTES) { "History exceeds this version's 8 MB limit. Existing data has not changed." }
        return bytes
    }

    fun decode(bytes: ByteArray, allowFutureDates: Boolean = false): List<DayEntry> {
        require(bytes.size <= MAX_BYTES) { "This history file is too large." }
        try {
            val root = JSONObject(bytes.toString(Charsets.UTF_8))
            require(root.getString("format") == "cyclekeep" && root.getInt("version") in 1..2) { "Unsupported backup version." }
            val array = root.getJSONArray("records")
            require(array.length() <= MAX_ENTRIES) { "Too many entries in this backup." }
            val entries = (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                val symptoms = item.getJSONArray("symptoms")
                DayEntry(LocalDate.parse(item.getString("date")), Flow.valueOf(item.getString("flow")),
                    item.getBoolean("period_start"), (0 until symptoms.length()).map { symptoms.getString(it) }, item.getString("note"), if (item.isNull("phase")) null else CyclePhase.valueOf(item.getString("phase"))).validate(allowFutureDates = allowFutureDates)
            }
            require(entries.map { it.date }.distinct().size == entries.size) { "The backup contains duplicate dates." }
            return entries.sortedBy { it.date }
        } catch (error: Exception) {
            throw IllegalArgumentException("This is not a valid Cyclekeep history. Existing entries have not changed.", error)
        }
    }

    fun cycleDay(entries: List<DayEntry>, today: LocalDate = LocalDate.now()): Long? =
        entries.filter { it.periodStart && !it.date.isAfter(today) }.maxByOrNull { it.date }
            ?.let { ChronoUnit.DAYS.between(it.date, today) + 1 }

    fun csv(entries: List<DayEntry>): ByteArray {
        fun cell(raw: String): String {
            val safe = if (raw.trimStart().firstOrNull() in listOf('=', '+', '-', '@') || raw.firstOrNull() in listOf('\t', '\r', '\n')) "'$raw" else raw
            return "\"${safe.replace("\"", "\"\"")}\""
        }
        return (listOf(listOf("date", "flow", "period_start", "symptoms", "note", "phase")) +
            entries.sortedBy { it.date }.map { listOf(it.date.toString(), it.flow.name, it.periodStart.toString(), it.symptoms.joinToString("; "), it.note, it.phase?.name ?: "") })
            .joinToString("\r\n", postfix = "\r\n") { row -> row.joinToString(",") { cell(it) } }.toByteArray(Charsets.UTF_8)
    }
}
