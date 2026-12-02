package dev.noobiegg.cyclekeep

fun matchesHistory(entry: DayEntry, query: String, flow: Flow?, phase: CyclePhase?, startsOnly: Boolean): Boolean =
    (flow == null || entry.flow == flow) && (phase == null || entry.phase == phase) &&
        (!startsOnly || entry.periodStart) && (query.isBlank() ||
        (entry.note + " " + entry.symptoms.joinToString(" ")).contains(query.trim(), ignoreCase = true))
