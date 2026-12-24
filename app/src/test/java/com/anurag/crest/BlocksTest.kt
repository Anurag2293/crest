package com.anurag.crest

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.ZoneId

class BlocksTest {
    private val tokyo = ZoneId.of("Asia/Tokyo")
    private val now = Instant.parse("2026-12-24T17:00:00Z")
    private val arsenal = Team("football:57", "Arsenal")
    private val palace = Team("football:354", "Crystal Palace")
    private val india = Team("cricket:india", "India")
    private val lanka = Team("cricket:sri lanka", "Sri Lanka")
    private val mercedes = Team("f1:mercedes", "Mercedes")

    private fun football(at: String, phase: Phase, home: Team, away: Team, hs: String? = null, aws: String? = null, detail: String = "Premier League") =
        Event("m$at", Sport.Football, Instant.parse(at), phase, "Premier League", detail, home = home, away = away, homeScore = hs, awayScore = aws)
    private fun cricket(phase: Phase, own: String?, other: String?, status: String) =
        Event("c", Sport.Cricket, Instant.parse("2026-12-24T13:30:00Z"), phase, "Tour", "", home = india, away = lanka, homeScore = own, awayScore = other, status = status)
    private fun f1(at: String, session: String, phase: Phase = Phase.Upcoming) =
        Event("f1:$at", Sport.F1, Instant.parse(at), phase, "Formula 1", session, title = "Bahrain Grand Prix")
    private fun of(team: Team, vararg e: Event) = Blocks.of(team, e.toList(), now, tokyo)

    @Test fun `next match says where and when in local time`() {
        val b = of(arsenal, football("2026-12-27T19:00:00Z", Phase.Upcoming, palace, arsenal))
        assertEquals("Arsenal", b.headline)
        assertEquals(listOf("at Crystal Palace", "Monday 4:00 AM"), b.lines)
        assertEquals(listOf("vs Crystal Palace", "In 12 days"), of(arsenal, football("2027-01-06T10:00:00Z", Phase.Upcoming, arsenal, palace)).lines)
    }

    @Test fun `a live score puts your team first`() {
        val b = of(arsenal, football("2026-12-24T16:00:00Z", Phase.Live, palace, arsenal, "1", "2"))
        assertEquals("Arsenal, live" to "2–1", b.label to b.headline)
        assertTrue(b.live)
        val c = of(india, cricket(Phase.Live, "191/8 (20)", "65/4 (8.1)", "Sri Lanka need 127 runs in 71 balls"))
        assertEquals("191/8" to listOf("Sri Lanka need 127 runs in 71 balls"), c.headline to c.lines)
        assertEquals("India" to listOf("Sri Lanka 65/4 (8.1)", "Sri Lanka chose to bat"), of(india, cricket(Phase.Live, null, "65/4 (8.1)", "Sri Lanka chose to bat")).run { headline to lines })
    }

    @Test fun `an overnight result stays until the next match is close`() {
        val won = football("2026-12-24T05:00:00Z", Phase.Done, arsenal, palace, "3", "2")
        assertEquals("3–2" to listOf("Beat Crystal Palace"), of(arsenal, won, football("2026-12-27T19:00:00Z", Phase.Upcoming, palace, arsenal)).run { headline to lines })
        assertEquals("Arsenal", of(arsenal, won, football("2026-12-24T18:00:00Z", Phase.Upcoming, palace, arsenal)).headline)
        assertEquals(emptyList<String>(), of(arsenal, won.copy(start = Instant.parse("2026-12-20T05:00:00Z"))).lines)
    }

    @Test fun `a postponed match is not next`() {
        assertEquals(null, of(arsenal, football("2026-12-26T19:00:00Z", Phase.Upcoming, palace, arsenal, detail = "Premier League, postponed")).event)
    }

    @Test fun `formula 1 counts down, then names the session`() {
        assertEquals(listOf("Bahrain, in 77 days"), of(mercedes, f1("2027-03-12T11:30:00Z", "Practice")).lines)
        assertEquals(listOf("Bahrain, qualifying", "Sunday 1:00 AM"), of(mercedes, f1("2026-12-26T16:00:00Z", "Qualifying")).lines)
        assertEquals("Race", of(mercedes, f1("2026-12-24T16:00:00Z", "Race", Phase.Live)).headline)
        assertEquals("Bahrain, qualifying", of(mercedes, f1("2026-12-24T10:00:00Z", "Practice", Phase.Done), f1("2026-12-26T16:00:00Z", "Qualifying")).lines[0])
    }

    @Test fun `live first, then results, then the soonest, then teams with nothing`() {
        val rapid = Team("chess:x", "FIDE World Rapid & Blitz Championships 2026, Rapid, Open")
        val events = mapOf(
            arsenal.id to listOf(football("2026-12-27T19:00:00Z", Phase.Upcoming, palace, arsenal)),
            palace.id to listOf(football("2026-12-24T05:00:00Z", Phase.Done, palace, arsenal, "0", "0")),
            india.id to listOf(cricket(Phase.Live, "94/2 (11)", null, "")),
            rapid.id to listOf(Event(rapid.id, Sport.Chess, Instant.parse("2026-12-26T11:05:00Z"), Phase.Upcoming, "Chess", "Round 1", title = rapid.name)),
        )
        val blocks = Blocks.build(listOf(lanka, arsenal, rapid, palace, india), now, tokyo) { events[it].orEmpty() }
        assertEquals(listOf(india, palace, rapid, arsenal, lanka), blocks.map { it.team })
        assertEquals("World Rapid & Blitz" to listOf("Rapid, Open, Round 1", "Tomorrow 8:05 PM"), blocks[2].run { headline to lines })
    }
}
