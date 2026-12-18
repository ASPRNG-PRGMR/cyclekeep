package dev.noobiegg.cyclekeep

import dev.noobiegg.cyclekeep.PeriodForecaster.Comparison
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.pow
import kotlin.random.Random

class PatternFitTest {
    private val start = LocalDate.of(2000, 1, 1)
    private fun alternating(n: Int) = List(n) { if (it % 2 == 0) 24L else 32L }
    private fun dates(lengths: List<Long>) = lengths.runningFold(start, LocalDate::plusDays)

    @Test fun zeroInitializationBoundAndInvalidFallback() {
        val origin = Origin(28, 1.0, 0.0)
        assertEquals(28L, Weights().predict(origin))
        assertEquals(32L, Weights(100.0).predict(origin))
        assertEquals(24L, Weights(-100.0).predict(origin))
        assertEquals(1L, Weights(-100.0).predict(origin.copy(median = 2)))
        assertEquals(28L, Weights(Double.NaN).predict(origin))
    }

    @Test fun gradientMatchesNumericalHuberLossWithRecencyAndPenalty() {
        val lengths = List(36) { 23L + it % 11 } + 5000L
        val origins = (4 until lengths.size).map { Origin.at(lengths, it) }
        val targets = lengths.drop(4)
        fun loss(a: Double, b: Double): Double {
            var total = 0.0
            var sum = 0.0
            for (age in 0 until 24) {
                val i = targets.lastIndex - age
                val weight = 2.0.pow(-age / 6.0)
                val error = abs(origins[i].median + 4 * Weights(a, b).output(origins[i]) - targets[i])
                sum += weight * (if (error <= 2) error * error / 2 else 2 * (error - 1))
                total += weight
            }
            return sum / total + 0.1 * (a * a + b * b)
        }
        val a = 0.31
        val b = -0.53
        val step = 1e-5
        val gradient = PatternFit.gradient(origins, targets, targets.size, Weights(a, b))
        assertEquals((loss(a + step, b) - loss(a - step, b)) / (2 * step), gradient.first, 1e-6)
        assertEquals((loss(a, b + step) - loss(a, b - step)) / (2 * step), gradient.second, 1e-6)
    }

    @Test fun requiresSixScoresOneDayGainAndNoWorseMaximum() {
        val wins = List(6) { Comparison(4, 3) }
        assertTrue(PeriodForecaster.qualifies(wins))
        assertFalse(PeriodForecaster.qualifies(wins.drop(1)))
        assertFalse(PeriodForecaster.qualifies(wins.drop(1) + Comparison(4, 4)))
        assertFalse(PeriodForecaster.qualifies(List(6) { Comparison(0, 0) }))
        assertFalse(PeriodForecaster.qualifies(List(5) { Comparison(4, 1) } + Comparison(4, 5)))
    }

    @Test fun coldStartAndSelectionUseOnlyPreviousTargets() {
        val all = alternating(14)
        for (i in 4..14) {
            val decision = PeriodForecaster.replay(all.take(i), true).last()
            assertEquals(i >= 8, decision.candidate != null)
            assertEquals(i == 14, decision.useCandidate)
            val prefix = dates(all.take(i))
            val result = PeriodForecaster.forecast(dates(all + 7000L), prefix.last(), true)
            assertEquals(PeriodForecaster.forecast(prefix, prefix.last(), true), result)
            assertEquals(i >= 10, result.recentMiss != null)
            assertEquals(prefix.last().plusDays(decision.days), result.nextStart)
        }
        val decisions = PeriodForecaster.replay(all + 7000L, true)
        assertEquals(PeriodForecaster.replay(all, true).last(), decisions[decisions.lastIndex - 1])
        assertEquals(0L, PeriodForecaster.forecast(dates(all), LocalDate.MAX).adjustment)
    }

    @Test fun boundedReplayMatchesIndependentPrefixesAndRecomputedErrors() {
        val rng = Random(1234)
        val histories = listOf(List(80) { 28L }, alternating(80), List(80) { 24L + it / 8 },
            List(80) { rng.nextLong(20, 38) }, alternating(76) + listOf(58L, 32L, 24L, 32L),
            alternating(75) + listOf(50000L, 24L, 32L, 24L, 32L))
        for (lengths in histories) {
            val dates = dates(lengths)
            val forecast = PeriodForecaster.forecast(dates, dates.last(), true)
            val original = PeriodForecaster.replay(lengths, true).last()
            assertEquals(80, forecast.completed)
            assertEquals(dates.last().plusDays(original.days), forecast.nextStart)
            val errors = (74..79).map { i ->
                abs(PeriodForecaster.replay(lengths.take(i), true).last().days - lengths[i])
            }.sorted()
            assertEquals((errors[2] + errors[3]) / 2.0, forecast.recentMiss!!, 0.0)
            assertEquals(forecast, PeriodForecaster.forecast(dates.reversed(), dates.last(), true))
            val edited = dates.toMutableList().apply { this[78] = this[78].plusDays(2) }
            val corrected = lengths.toMutableList().apply { this[77] += 2L; this[78] -= 2L }
            assertEquals(PeriodForecaster.forecast(dates(corrected), dates.last(), true),
                PeriodForecaster.forecast(edited, dates.last(), true))
        }
    }
}
