package com.anurag.crest

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class TimelineTest {
    private val tokyo = ZoneId.of("Asia/Tokyo")
    private val now = Instant.parse("2026-12-24T15:35:00Z")
    private fun match(id: String, at: String, phase: Phase = Phase.Upcoming, major: Boolean = true, home: String = "h$id") =
        Event(id, Sport.Football, Instant.parse(at), phase, "Premier League", "", home = Team(home, home), away = Team("a$id", "a$id"), major = major)
    private fun build(vararg e: Event, follows: Set<String> = emptySet(), only: String? = null) = Timeline.build(e.toList(), follows, only, now, tokyo)

    @Test fun `results, then now, then what is live, then what is next under its local day`() {
        val rows = build(match("next", "2026-12-26T15:00:00Z"), match("live", "2026-12-24T15:00:00Z", Phase.Live), match("done", "2026-12-24T05:00:00Z", Phase.Done))
        assertEquals(listOf("Day", "Item", "Now", "Item", "Day", "Item"), rows.map { it::class.simpleName })
        assertEquals("2026-12-27", (rows[4] as Row.Day).date.toString())
    }

    @Test fun `same league and kick-off fold together, followed teams stay out of the fold`() {
        val at = "2026-12-26T15:00:00Z"
        val items = build(match("1", at), match("2", at), match("3", at), match("4", at, home = "Arsenal"), follows = setOf("Arsenal")).filterIsInstance<Row.Item>()
        assertEquals(listOf("4", "1"), items.map { it.event.id })
        assertTrue(items[0].followed)
        assertEquals(2, items[1].more)
    }

    @Test fun `minor events appear only when followed, and a filter hides the rest`() {
        val minor = match("m", "2026-12-26T15:00:00Z", major = false, home = "Kent")
        assertTrue(build(minor).none { it is Row.Item })
        assertEquals(1, build(minor, follows = setOf("Kent")).count { it is Row.Item })
        assertTrue(build(match("1", "2026-12-26T15:00:00Z"), follows = setOf("Kent"), only = "Kent").none { it is Row.Item })
    }

    @Test fun `old results and far fixtures are left out`() {
        assertTrue(build(match("1", "2026-12-20T15:00:00Z", Phase.Done), match("2", "2027-01-20T15:00:00Z")).none { it is Row.Item })
    }
}
