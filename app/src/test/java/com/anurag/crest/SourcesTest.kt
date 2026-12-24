package com.anurag.crest

import com.anurag.crest.data.Chess
import com.anurag.crest.data.Cricket
import com.anurag.crest.data.F1
import com.anurag.crest.data.Football
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Instant

/** Each parser against a saved response from the real service. */
class SourcesTest {
    private fun file(name: String) = javaClass.classLoader!!.getResource(name)!!.readText()

    @Test fun `f1 calendar has the Bahrain sprint weekend in order`() {
        val bahrain = F1.parseCalendar(file("f1_calendar.json")).first()
        assertEquals("Bahrain", bahrain.name)
        assertEquals(listOf("Practice", "Sprint qualifying", "Sprint", "Qualifying", "Race"), bahrain.sessions.map { it.name })
        assertEquals(Instant.parse("2027-03-14T15:00:00Z"), bahrain.sessions.last().start)
    }

    @Test fun `f1 standings and last race`() {
        val d = F1.parseDrivers(file("f1_drivers.json"))
        assertEquals("Andrea Kimi Antonelli", d[0].name)
        assertEquals("442", d[0].points)
        assertEquals("f1:mercedes", d[0].team?.id)
        assertEquals("736", F1.parseConstructors(file("f1_constructors.json"))[0].points)
        val race = F1.parseResult(file("f1_last.json"))!!
        assertEquals("Abu Dhabi Grand Prix", race.race)
        assertEquals("Max Verstappen", race.rows[0].name)
    }

    @Test fun `chess broadcasts and games`() {
        val top = Chess.parseTop(file("chess_top.json"))
        val rapid = top.first()
        assertEquals("FIDE World Rapid & Blitz Championships 2026, Rapid, Open", rapid.name)
        assertEquals(Phase.Upcoming, rapid.phase)
        assertTrue(top.any { it.phase == Phase.Live })
        assertEquals(9, Chess.parseTour(file("chess_tour.json")).size)
        val g = Chess.parseGames(file("chess_round.json")).first { it.white.name == "Vignesh N R" }
        assertEquals("1" to "0", g.whiteScore to g.blackScore)
        assertEquals("f3b7", g.lastMove)
        assertEquals("Noah Ritzerveld", Chess.displayName(g.black.name))
    }

    @Test fun `cricsheet scorecard matches the published result`() {
        val c = Cricket.parseCard("1529237", file("cricsheet_odi.json"))
        assertEquals("India won by 9 wickets", c.result)
        val (sl, ind) = c.innings
        assertEquals("311/5" to "50", sl.score to sl.overs)
        assertEquals("314/1" to "47.2", ind.score to ind.overs)
        val gill = ind.batting.first { it.name == "Shubman Gill" }
        assertEquals(listOf(172, 157, 22, 3), listOf(gill.runs, gill.balls, gill.fours, gill.sixes))
        assertNull(gill.out)
        val bumrah = sl.bowling.first { it.name == "JJ Bumrah" }
        assertEquals(Triple(60, 63, 2), Triple(bumrah.balls, bumrah.runs, bumrah.wickets))
    }

    @Test fun `football matches keep scores only once play starts`() {
        val list = Football.parseMatches("""{"matches":[
          {"id":1,"utcDate":"2026-12-26T12:30:00Z","status":"TIMED","competition":{"name":"Premier League"},
           "homeTeam":{"id":58,"name":"Aston Villa FC","shortName":"Aston Villa"},"awayTeam":{"id":341,"name":"Leeds United FC","shortName":"Leeds United"},
           "score":{"fullTime":{"home":null,"away":null}}},
          {"id":2,"utcDate":"2026-12-21T20:00:00Z","status":"FINISHED","competition":{"name":"Premier League"},
           "homeTeam":{"id":61,"name":"Chelsea FC","shortName":"Chelsea"},"awayTeam":{"id":58,"name":"Aston Villa FC","shortName":"Aston Villa"},
           "score":{"fullTime":{"home":0,"away":2}}},
          {"id":3,"utcDate":"2026-12-30T20:00:00Z","status":"SCHEDULED","competition":{"name":"UEFA Champions League"},
           "homeTeam":{"id":null,"name":null},"awayTeam":{"id":null,"name":null},"score":{"fullTime":{"home":null,"away":null}}}]}""")
        assertEquals(listOf("Chelsea 0–2 Aston Villa", "Aston Villa vs Leeds United", "To be decided"), list.map { it.heading })
        assertEquals("football:58", list[1].home?.id)
    }

    @Test fun `football table drops filler group names but keeps real groups`() {
        fun table(group: String) = Football.parseTable("""{"season":{"currentMatchday":17},"standings":[{"type":"TOTAL","group":"$group","table":[
          {"position":1,"team":{"id":57,"name":"Arsenal FC","shortName":"Arsenal"},"playedGames":16,"goalDifference":14,"points":37}]}]}""")
        assertNull(table("Matchday").groups.single().first)
        assertEquals("Group A", table("Group A").groups.single().first)
        assertEquals("Arsenal", table("Matchday").groups.single().second.single().team.name)
    }

    @Test fun `cricket scores and a rejected key`() {
        val list = Cricket.parseScores("""{"status":"success","data":[
          {"id":"a","dateTimeGMT":"2026-12-24T13:30:00","matchType":"t20","status":"India need 74 runs","ms":"live",
           "t1":"India [IND]","t2":"Sri Lanka [SL]","t1s":"94/2 (11.3)","t2s":"167/6 (20)","series":"Sri Lanka tour of India"},
          {"id":"b","dateTimeGMT":"2026-12-26T09:00:00","matchType":"t20","status":"Match not started","ms":"fixture",
           "t1":"Kent [KENT]","t2":"Essex [ESS]","t1s":"","t2s":"","series":"County"},
          {"id":"c","dateTimeGMT":"2026-12-27T03:30:00","matchType":"odi","status":"","ms":"fixture",
           "t1":"Goa","t2":"Punjab","t1s":"","t2s":"","series":"Vijay Hazare Trophy"},
          {"id":"d","dateTimeGMT":"2026-12-27T13:30:00","matchType":"t20","status":"","ms":"fixture",
           "t1":"India [IND]","t2":"Sri Lanka [SL]","t1s":"","t2s":"","series":"Sri Lanka tour of India"}]}""")
        assertEquals(listOf("One-day, Vijay Hazare Trophy", "T20I, Sri Lanka tour of India"), list.drop(2).map { it.detail })
        assertEquals("India vs Sri Lanka", list[0].heading)
        assertEquals("India 94/2 (11.3)\nSri Lanka 167/6 (20)\nIndia need 74 runs", list[0].detail)
        assertTrue(list[0].major); assertFalse(list[1].major)
        for (reason in listOf("Invalid API Key", "Subscription invalid")) {
            val e = assertThrows(IOException::class.java) { Cricket.parseScores("""{"status":"failure","reason":"$reason"}""") }
            assertEquals("The key was not accepted.", e.message)
        }
        assertTrue(Cricket.looksLikeKey("00000000-0000-0000-0000-000000000000"))
        assertFalse(Cricket.looksLikeKey("badkey"))
    }

    @Test fun `club colors become a livery`() {
        val l = Liveries.fromNames("football:57", "Red / White")!!
        assertEquals(0xFFD81E2C to 0xFFF4F4F0, l.field to l.charge)
        assertNull(Liveries.fromNames("x", null))
    }
}
