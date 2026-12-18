package dev.noobiegg.cyclekeep

import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.tanh

/** One origin. The interval at this index is still unknown when constructing these inputs. */
internal data class Origin(val median: Long, val last: Double, val recent: Double) {
    val h1 = tanh(last)
    val h2 = tanh(recent)

    companion object {
        fun at(lengths: List<Long>, index: Int): Origin {
            val m = requireNotNull(CyclePattern.medianLength(lengths.subList(0, index)))
            val latest = lengths[index - 1]
            return Origin(m, (latest - m) / 7.0, ((latest + lengths[index - 2]) / 2.0 - m) / 7.0)
        }
    }
}

internal data class Weights(val first: Double = 0.0, val second: Double = 0.0) {
    fun output(origin: Origin) = tanh(first * origin.h1 + second * origin.h2)

    fun predict(origin: Origin): Long {
        val adjustment = 4 * output(origin)
        if (!adjustment.isFinite()) return origin.median
        return (origin.median + adjustment).roundToLong().coerceAtLeast(1)
    }
}

internal object PatternFit {
    const val WINDOW = 24
    private val recency = DoubleArray(WINDOW) { age -> 2.0.pow(-age / 6.0) }

    // Origins and outcomes have the same indices. Exclude the current outcome throughout.
    fun fit(origins: List<Origin>, targets: List<Long>, end: Int): Weights {
        var weights = Weights()
        repeat(32) {
            val gradient = gradient(origins, targets, end, weights)
            weights = Weights(weights.first - 0.02 * gradient.first, weights.second - 0.02 * gradient.second)
        }
        return weights
    }

    fun gradient(origins: List<Origin>, targets: List<Long>, end: Int, weights: Weights): Weights {
        var total = 0.0
        var first = 0.0
        var second = 0.0
        for (i in maxOf(0, end - WINDOW) until end) {
            val origin = origins[i]
            val y = weights.output(origin)
            val error = origin.median + 4 * y - targets[i]
            val weight = recency[end - 1 - i]
            // Huber derivative (delta = 2) times the derivative of 4 tanh.
            val slope = weight * error.coerceIn(-2.0, 2.0) * 4 * (1 - y * y)
            first += slope * origin.h1
            second += slope * origin.h2
            total += weight
        }
        return Weights(first / total + 0.2 * weights.first, second / total + 0.2 * weights.second)
    }
}
