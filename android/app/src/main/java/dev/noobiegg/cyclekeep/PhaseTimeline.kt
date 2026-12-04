package dev.noobiegg.cyclekeep

import java.time.LocalDate

/** Carries a person's dated phase choices forward without creating daily records. */
class PhaseTimeline(entries: List<DayEntry>) {
    private val markers = entries.filter { it.phase != null || it.periodStart }.sortedBy { it.date }

    fun phaseOn(date: LocalDate, through: LocalDate = LocalDate.now()): CyclePhase? {
        if (date > through) return markers.find { it.date == date }?.let { it.phase ?: CyclePhase.MENSTRUATION }
        val marker = markers.lastOrNull { it.date <= date } ?: return null
        return marker.phase ?: CyclePhase.MENSTRUATION
    }
}
