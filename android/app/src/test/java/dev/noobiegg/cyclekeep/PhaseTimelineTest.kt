package dev.noobiegg.cyclekeep

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class PhaseTimelineTest {
    private val day = LocalDate.of(2024, 2, 1)

    @Test fun phaseMarkersFillGapsAndPeriodStartRestartsMenstruation() {
        val entries = listOf(
            DayEntry(day, Flow.UNKNOWN, periodStart = true),
            DayEntry(day.plusDays(2), Flow.LIGHT),
            DayEntry(day.plusDays(5), Flow.UNKNOWN, phase = CyclePhase.FOLLICULAR),
            DayEntry(day.plusDays(9), Flow.UNKNOWN, phase = CyclePhase.OVULATION),
            DayEntry(day.plusDays(11), Flow.UNKNOWN, phase = CyclePhase.LUTEAL),
            DayEntry(day.plusDays(28), Flow.UNKNOWN, periodStart = true),
        )
        val timeline = PhaseTimeline(entries.reversed())
        assertNull(timeline.phaseOn(day.minusDays(1), day.plusDays(30)))
        assertEquals(CyclePhase.MENSTRUATION, timeline.phaseOn(day.plusDays(4), day.plusDays(30)))
        assertEquals(CyclePhase.FOLLICULAR, timeline.phaseOn(day.plusDays(8), day.plusDays(30)))
        assertEquals(CyclePhase.OVULATION, timeline.phaseOn(day.plusDays(10), day.plusDays(30)))
        assertEquals(CyclePhase.LUTEAL, timeline.phaseOn(day.plusDays(27), day.plusDays(30)))
        assertEquals(CyclePhase.MENSTRUATION, timeline.phaseOn(day.plusDays(29), day.plusDays(30)))
        assertNull(timeline.phaseOn(day.plusDays(30), day.plusDays(29)))
    }

    @Test fun removingMarkerCarriesPreviousPhaseAndPreservesDailyDetails() {
        val entries = listOf(DayEntry(day, Flow.UNKNOWN, phase = CyclePhase.FOLLICULAR),
            DayEntry(day.plusDays(2), Flow.MEDIUM, note = "A note", phase = CyclePhase.LUTEAL))
        assertEquals(CyclePhase.LUTEAL, PhaseTimeline(entries).phaseOn(day.plusDays(2), day.plusDays(4)))
        assertEquals(CyclePhase.FOLLICULAR, PhaseTimeline(entries.map { if (it.date == day.plusDays(2)) it.copy(phase = null) else it }).phaseOn(day.plusDays(2), day.plusDays(4)))
        assertEquals("A note", entries.last().note)
    }
}
