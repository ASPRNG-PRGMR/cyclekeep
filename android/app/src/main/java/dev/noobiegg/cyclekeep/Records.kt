package dev.noobiegg.cyclekeep

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

enum class Flow(val label: String, val symbol: String) {
    UNKNOWN("Not logged", ""), NONE("No bleeding", "○"), SPOTTING("Spotting", "·"), LIGHT("Light", "🩸"),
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
    val pain: Int? = null,
    val painDuration: PainDuration? = null,
) {
    fun validate(today: LocalDate = LocalDate.now(), allowFutureDates: Boolean = false): DayEntry {
        require((allowFutureDates || !date.isAfter(today)) && date.year in 1900..9999) { "Choose a supported date (1900–9999); future dates require developer mode." }
        require(!periodStart || flow == Flow.UNKNOWN || flow.isPeriod) { "A period start cannot have no bleeding or spotting recorded." }
        require(pain == null || pain in 0..10) { "Pain must be between 0 and 10." }
        require(painDuration == null || (pain != null && pain > 0)) { "Add a pain score before its duration." }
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

    fun encode(entries: List<DayEntry>, allowFutureDates: Boolean = false, care: CareData = CareData()): ByteArray {
        care.validate(allowFutureDates)
        require(entries.size <= MAX_ENTRIES) { "This version supports up to 10,000 entries." }
        require(entries.map { it.date }.distinct().size == entries.size) { "Duplicate dates are not supported." }
        val items = JSONArray()
        entries.sortedBy { it.date }.forEach { entry ->
            entry.validate(allowFutureDates = allowFutureDates)
            items.put(JSONObject().put("date", entry.date.toString()).put("flow", entry.flow.name)
                .put("period_start", entry.periodStart).put("symptoms", JSONArray(entry.symptoms)).put("note", entry.note).put("phase", entry.phase?.name ?: JSONObject.NULL).put("pain", entry.pain ?: JSONObject.NULL).put("pain_duration", entry.painDuration?.name ?: JSONObject.NULL))
        }
        val bytes = JSONObject().put("format", "cyclekeep").put("version", 3).put("records", items).put("care", care.json()).toString(2).toByteArray(Charsets.UTF_8)
        require(bytes.size <= MAX_BYTES) { "History exceeds this version's 8 MB limit. Existing data has not changed." }
        return bytes
    }

    fun decode(bytes: ByteArray, allowFutureDates: Boolean = false): List<DayEntry> = decodeSnapshot(bytes, allowFutureDates).entries

    fun decodeSnapshot(bytes: ByteArray, allowFutureDates: Boolean = false): HistorySnapshot {
        require(bytes.size <= MAX_BYTES) { "This history file is too large." }
        try {
            val root = JSONObject(bytes.toString(Charsets.UTF_8))
            require(root.getString("format") == "cyclekeep" && root.wholeNumber("version") in 1..3) { "Unsupported backup version." }
            val array = root.getJSONArray("records")
            require(array.length() <= MAX_ENTRIES) { "Too many entries in this backup." }
            val entries = (0 until array.length()).map { index ->
                val item = array.getJSONObject(index)
                val symptoms = item.getJSONArray("symptoms")
                DayEntry(LocalDate.parse(item.getString("date")), Flow.valueOf(item.getString("flow")),
                    item.getBoolean("period_start"), (0 until symptoms.length()).map { symptoms.getString(it) }, item.getString("note"), if (item.isNull("phase")) null else CyclePhase.valueOf(item.getString("phase")),
                    if (item.isNull("pain")) null else item.wholeNumber("pain"),
                    if (item.isNull("pain_duration")) null else PainDuration.valueOf(item.getString("pain_duration"))).validate(allowFutureDates = allowFutureDates)
            }
            require(entries.map { it.date }.distinct().size == entries.size) { "The backup contains duplicate dates." }
            val care = if (root.wholeNumber("version") >= 3) CareData.parse(root.getJSONObject("care")) else CareData()
            care.validate(allowFutureDates)
            return HistorySnapshot(entries.sortedBy { it.date }, care)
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
        return (listOf(listOf("date", "flow", "period_start", "symptoms", "note", "phase", "pain_0_to_10", "pain_duration")) +
            entries.sortedBy { it.date }.map { listOf(it.date.toString(), it.flow.name, it.periodStart.toString(), it.symptoms.joinToString("; "), it.note, it.phase?.name ?: "", it.pain?.toString() ?: "", it.painDuration?.label ?: "") })
            .joinToString("\r\n", postfix = "\r\n") { row -> row.joinToString(",") { cell(it) } }.toByteArray(Charsets.UTF_8)
    }
}
