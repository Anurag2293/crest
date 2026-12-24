package com.anurag.crest

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

sealed interface Row {
    data class Day(val date: LocalDate) : Row
    /** [more] counts the events of the same league and time folded into this row. */
    data class Item(val event: Event, val followed: Boolean, val more: Int = 0) : Row
    data object Now : Row
}

object Timeline {
    private val past = Duration.ofHours(36)
    private val ahead = Duration.ofDays(6)

    /** Finished events, then what is on now, then what is next. [only] narrows it to one followed team. */
    fun build(events: List<Event>, follows: Set<String>, only: String?, now: Instant, zone: ZoneId): List<Row> {
        val items = events
            .filter { it.phase == Phase.Live || it.start in (now - past)..(now + ahead) }
            .map { Row.Item(it, it.follows.any(follows::contains)) }
            .filter { if (only != null) only in it.event.follows else it.followed || it.event.major }
            .sortedWith(compareBy({ it.event.start }, { !it.followed }))
        val done = fold(items.filter { it.event.phase == Phase.Done })
        val live = items.filter { it.event.phase == Phase.Live }.sortedByDescending { it.followed }
        val next = fold(items.filter { it.event.phase == Phase.Upcoming })

        val rows = mutableListOf<Row>()
        var day: LocalDate? = null
        fun add(list: List<Row.Item>) = list.forEach {
            val d = it.event.start.atZone(zone).toLocalDate()
            if (d != day) { rows += Row.Day(d); day = d }
            rows += it
        }
        add(done)
        rows += Row.Now
        rows += live
        day = now.atZone(zone).toLocalDate()
        add(next)
        return rows
    }

    private fun fold(items: List<Row.Item>): List<Row.Item> {
        val groups = LinkedHashMap<Any, Row.Item>()
        for (i in items) {
            val key: Any = if (i.followed) i.event.id else Triple(i.event.sport, i.event.league, i.event.start)
            val first = groups[key]
            // Chess events share a league name but are separate tournaments.
            if (first == null || i.event.sport == Sport.Chess) groups[if (first == null) key else i.event.id] = i
            else groups[key] = first.copy(more = first.more + 1)
        }
        return groups.values.toList()
    }
}
