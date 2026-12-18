package dev.noobiegg.cyclekeep

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

/** Calendar estimates only; never infers ovulation or writes observed bleeding. */
object CyclePattern {
    fun starts(entries: List<DayEntry>) = entries.filter { it.periodStart }.map { it.date }.sorted()
    fun intervals(entries: List<DayEntry>) = starts(entries).zipWithNext { a, b -> ChronoUnit.DAYS.between(a, b) }.takeLast(6)
    fun typicalLength(entries: List<DayEntry>): Long? = medianLength(intervals(entries))

    internal fun medianLength(intervals: List<Long>): Long? {
        val lengths = intervals.takeLast(6).sorted()
        if (lengths.size < 4) return null
        return (lengths[(lengths.size - 1) / 2] + lengths[lengths.size / 2]) / 2
    }
    fun nextStart(entries: List<DayEntry>): LocalDate? = typicalLength(entries)?.let { starts(entries).last().plusDays(it) }
    fun conflict(entries: List<DayEntry>, date: LocalDate, duration: Int): LocalDate? =
        starts(entries).firstOrNull { it != date && abs(ChronoUnit.DAYS.between(it, date)) < duration }
    fun early(entries: List<DayEntry>, date: LocalDate, fallbackLength: Int): Boolean {
        val previous = starts(entries).lastOrNull { it < date } ?: return false
        return ChronoUnit.DAYS.between(previous, date) < (typicalLength(entries) ?: fallbackLength.toLong())
    }
    fun expected(entries: List<DayEntry>, date: LocalDate, duration: Int): Boolean {
        if (entries.any { it.date == date && it.flow != Flow.UNKNOWN }) return false
        val start = starts(entries).lastOrNull { it <= date } ?: return false
        // A recorded end of bleeding takes priority over the preferred duration.
        return ChronoUnit.DAYS.between(start, date) < duration &&
            entries.none { it.date > start && it.date <= date &&
                ((it.flow != Flow.UNKNOWN && !it.flow.isPeriod) || (it.phase != null && it.phase != CyclePhase.MENSTRUATION)) }
    }
    fun samples(today: LocalDate = LocalDate.now()): List<DayEntry> = (0..6).flatMap { cycle ->
        val start = today.minusDays(3 + cycle * 28L)
        ((0..5).toList() + listOf(7, 14, 21)).mapNotNull { day ->
            val date = start.plusDays(day.toLong())
            if (date > today) null else DayEntry(date,
                listOf(Flow.MEDIUM, Flow.HEAVY, Flow.LIGHT, Flow.LIGHT, Flow.SPOTTING, Flow.NONE).getOrElse(day) { Flow.NONE },
                day == 0, if (day == 0) symptomOptions else emptyList(), "Developer sample", when (day) { in 0..3 -> CyclePhase.MENSTRUATION; 7 -> CyclePhase.FOLLICULAR; 14 -> CyclePhase.OVULATION; 21 -> CyclePhase.LUTEAL; else -> null },
                pain = if (day == 0) 2 + cycle else if (day == 5) 0 else null,
                painDuration = if (day == 0) PainDuration.entries[cycle % PainDuration.entries.size] else null)
        }
    }.sortedBy { it.date }
}
