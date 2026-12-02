package dev.noobiegg.cyclekeep

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class HistoryFiltersTest {
    private val record = DayEntry(LocalDate.of(2025, 1, 1), Flow.LIGHT, true, listOf("Cramps"), "Rest day", CyclePhase.MENSTRUATION)
    @Test fun filtersCombineAndSearchIsTrimmedAndCaseInsensitive() {
        assertTrue(matchesHistory(record, " rest ", Flow.LIGHT, CyclePhase.MENSTRUATION, true))
        assertTrue(matchesHistory(record, "CRAMPS", null, null, false))
        assertFalse(matchesHistory(record, "unknown", null, null, false))
        assertFalse(matchesHistory(record, "", Flow.HEAVY, null, false))
        assertFalse(matchesHistory(record, "", null, CyclePhase.LUTEAL, false))
        assertFalse(matchesHistory(record.copy(periodStart = false), "", null, null, true))
        assertTrue(matchesHistory(record.copy(phase = null), "", null, null, false))
    }
}
