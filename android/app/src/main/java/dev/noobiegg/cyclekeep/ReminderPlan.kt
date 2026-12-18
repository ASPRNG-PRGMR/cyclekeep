package dev.noobiegg.cyclekeep

import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

internal enum class ReminderStage(val days: Long, val label: String, val title: String) {
    FIVE(-5, "5 days before", "About 5 days to go"),
    TWO(-2, "2 days before", "About 2 days to go"),
    TODAY(0, "On the day", "Your period may start today"),
    FOLLOW_UP(2, "2 days after", "Has your period started?");

    fun body(estimate: LocalDate): String {
        val date = estimate.format(DateTimeFormatter.ofPattern("d MMMM"))
        return when (this) {
            FIVE -> "Your next period is estimated around $date. Timing can vary."
            TWO -> "Your period may start around $date. A good time to pack supplies."
            TODAY -> "Today is your estimated start date. Log your period when it starts."
            FOLLOW_UP -> "Your estimate was $date. If your period has started, log the first day."
        }
    }
}

internal data class ReminderPlan(
    val enabled: Boolean = false,
    val hour: Int = 9,
    val stages: Set<ReminderStage> = ReminderStage.entries.toSet(),
) {
    fun upcoming(estimate: LocalDate?, now: ZonedDateTime): Map<ReminderStage, ZonedDateTime> {
        if (!enabled || estimate == null) return emptyMap()
        return ReminderStage.entries.filter { it in stages }.associateWith {
            estimate.plusDays(it.days).atTime(hour, 0).atZone(now.zone)
        }.filterValues { it.isAfter(now) }
    }

    fun due(estimate: LocalDate, today: LocalDate): ReminderStage? =
        if (!enabled) null else stages.singleOrNull { estimate.plusDays(it.days) == today }
}
