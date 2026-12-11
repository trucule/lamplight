package com.etducky.lamplight.data

import java.time.Duration
import java.time.Instant

/** One cell of a guide row. A null program is a stretch with no guide data. */
@DoNotMutate
data class GuideSlot(val program: Item?, val minutes: Int)

fun parseInstant(text: String?): Instant? = text?.let { runCatching { Instant.parse(it) }.getOrNull() }

/**
 * Lays a channel's programs out across the guide window. Each slot's minutes are clipped to the
 * window, and the slots always add up to the full window so every row lines up.
 */
fun guideSlots(programs: List<Item>, windowStart: Instant, windowEnd: Instant): List<GuideSlot> {
    val slots = programs.mapNotNull { slot(it, windowStart, windowEnd) }
    val unfilled = minutesBetween(windowStart, windowEnd) - slots.sumOf { it.minutes }
    return if (unfilled > 0) slots + GuideSlot(null, unfilled) else slots
}

private fun slot(program: Item, windowStart: Instant, windowEnd: Instant): GuideSlot? {
    val start = parseInstant(program.startDate) ?: return null
    val end = parseInstant(program.endDate) ?: return null
    val minutes = minutesBetween(maxOf(start, windowStart), minOf(end, windowEnd))
    return GuideSlot(program, minutes).takeIf { minutes > 0 }
}

private fun minutesBetween(start: Instant, end: Instant): Int = Duration.between(start, end).toMinutes().toInt()
