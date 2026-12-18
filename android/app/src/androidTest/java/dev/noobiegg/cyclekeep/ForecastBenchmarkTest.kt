package dev.noobiegg.cyclekeep

import android.os.Bundle
import android.os.Debug
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import kotlin.system.measureNanoTime

class ForecastBenchmarkTest {
    @Test fun fullHistory() {
        val today = LocalDate.of(2026, 1, 1)
        // Stress input extraction with 10,000 explicit starts and two distinct lengths.
        val entries = List(Records.MAX_ENTRIES) { i ->
            val offset = Records.MAX_ENTRIES - 1 - i
            DayEntry(today.minusDays(4L * offset + offset % 2), Flow.UNKNOWN, true)
        }
        fun runForecast() = runBlocking {
            withContext(Dispatchers.Default) {
                val starts = entries.mapNotNull { if (it.periodStart) it.date else null }
                PeriodForecaster.calculate(starts, today, true)
            }
        }
        val expected = runForecast()
        assertEquals(9999, expected.selected.completed)
        repeat(20) { assertEquals(expected, runForecast()) }
        fun allocated() = Debug.getRuntimeStat("art.gc.bytes-allocated").toLong()
        val before = allocated()
        val times = LongArray(100) { measureNanoTime { assertEquals(expected, runForecast()) } }
        val bytes = (allocated() - before) / times.size
        times.sort()
        val median = (times[49] + times[50]) / 2_000_000.0
        val p95 = times[94] / 1_000_000.0
        InstrumentationRegistry.getInstrumentation().sendStatus(0, Bundle().apply {
            putString("stream", "Forecast median ${median} ms, p95 ${p95} ms, ~${bytes} allocated bytes/run\n")
        })
    }
}
