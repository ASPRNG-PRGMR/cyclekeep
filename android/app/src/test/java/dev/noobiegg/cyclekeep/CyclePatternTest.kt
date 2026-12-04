package dev.noobiegg.cyclekeep

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class CyclePatternTest {
    private val start = LocalDate.of(2025, 1, 1)
    private val entries = listOf(DayEntry(start, Flow.LIGHT, true))

    @Test fun duplicateStartGuardWorksBothDirectionsAndAllowsEditingOriginal() {
        assertEquals(start, CyclePattern.conflict(entries, start.plusDays(4), 5))
        assertEquals(start, CyclePattern.conflict(entries, start.minusDays(4), 5))
        assertNull(CyclePattern.conflict(entries, start, 5))
        assertNull(CyclePattern.conflict(entries, start.plusDays(5), 5))
        assertTrue(CyclePattern.early(entries, start.plusDays(5), 28))
        assertFalse(CyclePattern.early(entries, start.plusDays(28), 28))
    }
    @Test fun expectedDaysAreBoundedAndObservationsTakePriority() {
        assertFalse(CyclePattern.expected(entries, start, 5))
        assertTrue(CyclePattern.expected(entries, start.plusDays(4), 5))
        assertFalse(CyclePattern.expected(entries, start.plusDays(5), 5))
        val ended = entries + DayEntry(start.plusDays(2), Flow.NONE)
        assertFalse(CyclePattern.expected(ended, start.plusDays(3), 5))
        val phaseChanged = entries + DayEntry(start.plusDays(2), Flow.UNKNOWN, phase = CyclePhase.FOLLICULAR)
        assertFalse(CyclePattern.expected(phaseChanged, start.plusDays(3), 5))
        val unspecified = entries + DayEntry(start.plusDays(2), Flow.UNKNOWN, note = "Rested")
        assertTrue(CyclePattern.expected(unspecified, start.plusDays(3), 5))
        assertFalse(CyclePattern.expected(entries, start.minusDays(1), 5))
    }
    @Test fun predictionNeedsFourCompletedIntervalsAndUsesMedian() {
        val history = listOf(0L, 28L, 58L, 86L, 118L).map { DayEntry(start.plusDays(it), Flow.LIGHT, true) }
        assertNull(CyclePattern.nextStart(history.take(4)))
        assertEquals(29L, CyclePattern.typicalLength(history))
        assertEquals(start.plusDays(147), CyclePattern.nextStart(history.reversed()))
    }
    @Test fun samplesCoverAllFlowsAndSymptomsWithoutFutureDates() {
        val sample = CyclePattern.samples(start)
        assertEquals(7, sample.count { it.periodStart })
        assertEquals(Flow.entries.toSet() - Flow.UNKNOWN, sample.map { it.flow }.toSet())
        assertEquals(CyclePhase.entries.toSet(), sample.mapNotNull { it.phase }.toSet())
        assertTrue(sample.all { it.date <= start })
        assertEquals(sample.size, sample.map { it.date }.distinct().size)
        assertEquals(symptomOptions.toSet(), sample.flatMap { it.symptoms }.toSet())
        assertEquals(28L, CyclePattern.typicalLength(sample))
    }
}
