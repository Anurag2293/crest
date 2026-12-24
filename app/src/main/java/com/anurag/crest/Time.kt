package com.anurag.crest

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

private val clock = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
fun Instant.clock(zone: ZoneId = ZoneId.systemDefault()): String = clock.format(atZone(zone))
fun Instant.day(zone: ZoneId = ZoneId.systemDefault()): LocalDate = atZone(zone).toLocalDate()

fun LocalDate.relative(today: LocalDate = LocalDate.now()): String = when (val n = ChronoUnit.DAYS.between(today, this)) {
    0L -> "Today"
    1L -> "Tomorrow"
    -1L -> "Yesterday"
    in 2L..6L, in -6L..-2L -> dayOfWeek.getDisplayName(TextStyle.FULL, Locale.US)
    else -> if (n > 0) "In $n days" else toString()
}

/** "Monday 4:00 AM" for the coming week, "In 12 days" beyond it. */
fun Instant.moment(now: Instant, zone: ZoneId = ZoneId.systemDefault()): String {
    val today = now.day(zone)
    val day = day(zone)
    return if (ChronoUnit.DAYS.between(today, day) > 6) day.relative(today) else "${day.relative(today)} ${clock(zone)}"
}

/** Ready for the middle of a sentence: "tomorrow 8:05 PM", but still "Monday 4:00 AM". */
fun String.inline(): String = if (listOf("In ", "Today", "Tomorrow", "Yesterday").any(::startsWith)) replaceFirstChar { it.lowercase() } else this
