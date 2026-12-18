package dev.noobiegg.cyclekeep

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId

class ReminderPlanTest {
    private val estimate = LocalDate.of(2024, 3, 2)
    private val zone = ZoneId.of("Asia/Kolkata")
    private val now = estimate.minusDays(5).atTime(8, 30).atZone(zone)
    private val plan = ReminderPlan(enabled = true)

    @Test fun estimatesAndConsentAreBothRequired() {
        assertTrue(ReminderPlan().upcoming(estimate, now).isEmpty())
        assertTrue(plan.upcoming(null, now).isEmpty())
        assertNull(ReminderPlan().due(estimate, estimate))
        assertNull(plan.due(estimate.plusDays(28), estimate))
        assertNull(plan.due(estimate, estimate.plusDays(3)))
    }

    @Test fun fourLocalRemindersSkipPastTimesAndStopAfterFollowUp() {
        val dates = plan.upcoming(estimate, now)
        assertEquals(listOf("2024-02-26", "2024-02-29", "2024-03-02", "2024-03-04"),
            dates.values.map { it.toLocalDate().toString() })
        dates.forEach { (stage, time) ->
            assertEquals(9, time.hour)
            assertEquals(stage, plan.due(estimate, time.toLocalDate()))
            assertFalse(stage in plan.upcoming(estimate, time))
        }
        assertTrue(plan.upcoming(estimate, now.plusDays(8)).isEmpty())
    }

    @Test fun selectionAndWallClockSurviveDaylightSavingChange() {
        val local = now.withZoneSameInstant(ZoneId.of("America/New_York"))
        val chosen = plan.copy(hour = 19, stages = setOf(ReminderStage.TWO, ReminderStage.FOLLOW_UP))
        val next = estimate.plusDays(8)
        val dates = chosen.upcoming(next, local)
        assertEquals(2, dates.size)
        assertTrue(dates.values.all { it.hour == 19 })
        assertNotEquals(dates.values.first().offset, dates.values.last().offset)
        assertNull(chosen.due(next, next))
    }
}
