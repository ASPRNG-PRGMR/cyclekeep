package dev.noobiegg.cyclekeep

import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.abs

internal data class PeriodForecast(
    val completed: Int,
    val nextStart: LocalDate? = null,
    val adjustment: Long = 0,
    val recentMiss: Double? = null,
)

internal data class ForecastDecision(val median: Long, val candidate: Long?, val useCandidate: Boolean) {
    val days = if (useCandidate) requireNotNull(candidate) else median
}

internal data class ForecastResult(val baseline: PeriodForecast, val selected: PeriodForecast)

internal object PeriodForecaster {
    private const val SCORES = 6
    private const val MIN_HISTORY = 4
    // Six earlier comparisons for each of six past decisions, plus the current fit.
    private const val HISTORY = 2 * SCORES + PatternFit.WINDOW + 6 + 1

    fun forecast(starts: List<LocalDate>, reference: LocalDate, learn: Boolean = false): PeriodForecast =
        calculate(starts, reference, learn).selected

    fun calculate(starts: List<LocalDate>, reference: LocalDate, learn: Boolean): ForecastResult {
        // Count the whole history, retaining only the distinct dates needed for replay.
        val dates = ArrayDeque<LocalDate>(HISTORY + 1)
        var count = 0
        for (date in starts.sorted()) {
            if (date > reference) break
            if (dates.lastOrNull() == date) continue
            if (dates.size > HISTORY) dates.removeFirst()
            dates.addLast(date)
            count++
        }
        val completed = (count - 1).coerceAtLeast(0)
        val lengths = dates.zipWithNext { a, b -> ChronoUnit.DAYS.between(a, b) }
        val baseline = if (completed < MIN_HISTORY) {
            PeriodForecast(completed)
        } else estimate(dates.last(), completed, lengths, false)
        val selected = if (learn && completed >= 8) {
            try {
                estimate(dates.last(), completed, lengths, true)
            } catch (_: ArithmeticException) {
                baseline
            }
        } else baseline
        return ForecastResult(baseline, selected)
    }

    private fun estimate(latest: LocalDate, completed: Int, lengths: List<Long>, learn: Boolean): PeriodForecast {
        val decisions = replay(lengths, learn)
        val current = decisions.last()
        val misses = decisions.dropLast(1).takeLast(SCORES)
        val recentMiss = if (misses.size == SCORES) {
            val errors = misses.mapIndexed { i, decision ->
                abs(decision.days - lengths[lengths.size - SCORES + i])
            }.sorted()
            (errors[2] + errors[3]) / 2.0
        } else null
        return PeriodForecast(completed, latest.plusDays(current.days), current.days - current.median, recentMiss)
    }

    /** Replay the last twelve outcomes plus today. The first four intervals have no forecast. */
    internal fun replay(lengths: List<Long>, learn: Boolean): List<ForecastDecision> {
        if (!learn || lengths.size < 8) {
            return (maxOf(MIN_HISTORY, lengths.size - SCORES)..lengths.size).map { i ->
                ForecastDecision(requireNotNull(CyclePattern.medianLength(lengths.subList(0, i))), null, false)
            }
        }
        val targets = lengths.drop(MIN_HISTORY)
        val origins = (MIN_HISTORY..lengths.size).map { Origin.at(lengths, it) }
        val scores = ArrayDeque<Comparison>()
        return (maxOf(0, targets.size - 2 * SCORES)..targets.size).map { i ->
            val origin = origins[i]
            val candidate = if (i >= 4) PatternFit.fit(origins, targets, i).predict(origin) else null
            val decision = ForecastDecision(origin.median, candidate, qualifies(scores))
            // Only reveal this target after selection. Today's outcome is still missing.
            if (candidate != null && i < targets.size) {
                if (scores.size == SCORES) scores.removeFirst()
                scores.addLast(Comparison(abs(origin.median - targets[i]), abs(candidate - targets[i])))
            }
            decision
        }
    }

    internal data class Comparison(val medianError: Long, val candidateError: Long)

    internal fun qualifies(scores: List<Comparison>): Boolean =
        scores.size == SCORES &&
            scores.sumOf { it.medianError - it.candidateError } >= SCORES &&
            scores.maxOf { it.candidateError } <= scores.maxOf { it.medianError }
}
