package dev.noobiegg.cyclekeep

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.random.Random

/** Fixed synthetic evaluation set, separate from development fixtures. Only aggregate errors leave this test. */
class ForecastEvaluationTest {
    // Ridge regression on the raw weekly deviations, with the same window, recency and display limit.
    private fun linear(lengths: List<Long>): Long {
        var xx = 0.0
        var xy = 0.0
        var yy = 0.0
        var xt = 0.0
        var yt = 0.0
        var total = 0.0
        for (i in maxOf(4, lengths.size - 24) until lengths.size) {
            val (median, x, y) = Origin.at(lengths, i)
            val weight = 2.0.pow(-(lengths.lastIndex - i) / 6.0)
            val t = lengths[i] - median
            total += weight
            xx += weight * x * x
            xy += weight * x * y
            yy += weight * y * y
            xt += weight * x * t
            yt += weight * y * t
        }
        xx += 0.1 * total
        yy += 0.1 * total
        val det = xx * yy - xy * xy
        val (median, x, y) = Origin.at(lengths, lengths.size)
        val offset = (x * (yy * xt - xy * yt) + y * (xx * yt - xy * xt)) / det
        return (median + offset.coerceIn(-4.0, 4.0)).roundToLong().coerceAtLeast(1)
    }

    private fun List<Long>.stats(): String {
        val sorted = sorted()
        val middle = (sorted[(size - 1) / 2] + sorted[size / 2]) / 2.0
        return String.format(Locale.ROOT, "%.2f/%.1f/%d", average(), middle, sorted.last())
    }

    @Test fun heldOutHistories() {
        println("scenario intervals coverage NN-uses selected(mean/median/max) baseline matched[NN median last ridge selected]")
        for (n in listOf(12, 24, 60)) {
            for (scenario in listOf("steady", "drift", "alternating", "low", "high", "missed", "long")) {
                val selected = mutableListOf<Long>()
                val baseline = mutableListOf<Long>()
                val matched = List(5) { mutableListOf<Long>() }
                var uses = 0
                val count = 12
                repeat(count) { trial ->
                    val random = Random(88000 + 100 * n + trial)
                    val base = random.nextLong(27, 32)
                    val lengths = List(n) { i ->
                        val jitter = random.nextLong(-2, 3)
                        when (scenario) {
                            "steady" -> base
                            "drift" -> base + i / 6 + jitter
                            "alternating" -> base + (if ((trial + i) % 2 == 0) 5 else -5) + jitter
                            "high" -> base + random.nextLong(-8, 9)
                            "missed" -> base + jitter + (if (i == n * 3 / 4) base else 0)
                            "long" -> if (i == n * 3 / 4) 365L else base + jitter
                            else -> base + jitter
                        }
                    }
                    for (i in 4 until n) {
                        val prefix = lengths.take(i)
                        val decision = PeriodForecaster.replay(prefix, true).last()
                        if (decision.useCandidate) uses++
                        val target = lengths[i]
                        selected += abs(decision.days - target)
                        baseline += abs(decision.median - target)
                        decision.candidate?.let { nn ->
                            listOf(nn, decision.median, prefix.last(), linear(prefix), decision.days)
                                .forEachIndexed { index, days -> matched[index] += abs(days - target) }
                        }
                    }
                }
                assertEquals(count * (n - 4), selected.size)
                assertEquals(count * (n - 8), matched.first().size)
                println("$scenario $n ${selected.size}/${n * count} $uses ${selected.stats()} ${baseline.stats()} " +
                    matched.joinToString(" ") { it.stats() })
            }
        }
    }
}
