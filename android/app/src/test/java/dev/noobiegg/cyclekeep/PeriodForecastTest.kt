package dev.noobiegg.cyclekeep

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class PeriodForecastTest {
    private val start = LocalDate.of(2023, 10, 11)
    private fun dates(vararg lengths: Int) = lengths.runningFold(start) { day, length -> day.plusDays(length.toLong()) }

    @Test fun requiresFiveDistinctStartsThroughReferenceDate() {
        val history = dates(28, 30, 28, 32, 58)
        val input = history.reversed() + history[2]
        assertEquals(PeriodForecast(0), PeriodForecaster.forecast(input, start.minusDays(1)))
        assertEquals(PeriodForecast(3), PeriodForecaster.forecast(input, history[4].minusDays(1)))
        assertEquals(PeriodForecast(4, history[4].plusDays(29)), PeriodForecaster.forecast(input, history[4]))
        assertEquals(PeriodForecast(5, history.last().plusDays(30)), PeriodForecaster.forecast(input, history.last()))
    }

    @Test fun matchesExistingIntegerMedianAcrossYearsLeapDaysAndExpiredEstimates() {
        val history = dates(28, 28, 28, 29, 28, 31, 34, 35, 36, 38)
        assertEquals(LocalDate.of(2024, 2, 29), PeriodForecaster.forecast(history, history[4]).nextStart)
        for (size in 1..history.size) {
            val prefix = history.take(size)
            val expected = CyclePattern.nextStart(prefix.map { DayEntry(it, Flow.UNKNOWN, true) })
            assertEquals(expected, PeriodForecaster.forecast(prefix, prefix.last().plusYears(1)).nextStart)
        }
        assertEquals(history.last().plusDays(34), PeriodForecaster.forecast(history, history.last()).nextStart)
    }
}
