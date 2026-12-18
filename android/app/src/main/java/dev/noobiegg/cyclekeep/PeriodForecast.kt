package dev.noobiegg.cyclekeep

import java.time.LocalDate
import java.time.temporal.ChronoUnit

internal data class PeriodForecast(
    val completed: Int,
    val nextStart: LocalDate? = null,
)

internal object PeriodForecaster {
    fun forecast(starts: List<LocalDate>, reference: LocalDate): PeriodForecast {
        val dates = starts.filter { it <= reference }.distinct().sorted()
        val completed = (dates.size - 1).coerceAtLeast(0)
        val lengths = dates.takeLast(7).zipWithNext { a, b -> ChronoUnit.DAYS.between(a, b) }
        val median = CyclePattern.medianLength(lengths) ?: return PeriodForecast(completed)
        return PeriodForecast(completed, dates.last().plusDays(median))
    }
}
