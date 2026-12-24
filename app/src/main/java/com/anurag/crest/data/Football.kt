package com.anurag.crest.data

import com.anurag.crest.Event
import com.anurag.crest.Phase
import com.anurag.crest.Sport
import com.anurag.crest.Team
import org.json.JSONObject
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

data class TableRow(val position: Int, val team: Team, val played: Int, val goalDifference: Int, val points: Int)
data class Table(val matchday: Int?, val groups: List<Pair<String?, List<TableRow>>>)

/** The competitions in football-data.org's free tier that have a table worth browsing. */
enum class League(val code: String, val label: String) {
    PremierLeague("PL", "Premier League"),
    ChampionsLeague("CL", "Champions League"),
    LaLiga("PD", "La Liga"),
    SerieA("SA", "Serie A"),
    Bundesliga("BL1", "Bundesliga"),
    Ligue1("FL1", "Ligue 1"),
    Eredivisie("DED", "Eredivisie"),
    PrimeiraLiga("PPL", "Primeira Liga"),
    Championship("ELC", "Championship"),
    Brasileirao("BSA", "Brasileirão");

    /** The name its matches carry. */
    val matches get() = if (this == ChampionsLeague) "UEFA Champions League" else label
}

class Football(private val net: Net, private val key: () -> String) {
    private val api = "https://api.football-data.org/v4"
    private suspend fun get(path: String, ttl: Duration, cacheKey: String = "$api$path") =
        net.text("$api$path", ttl, mapOf("X-Auth-Token" to key()), cacheKey)

    /** Yesterday to five days out. The API allows a ten-day window. */
    suspend fun matches(live: Boolean): List<Event> {
        val today = LocalDate.now(ZoneOffset.UTC)
        return parseMatches(
            get("/matches?dateFrom=${today.minusDays(2)}&dateTo=${today.plusDays(6)}", Duration.ofMinutes(if (live) 1 else 15))
        )
    }

    /** A club's own season, for its last result and for fixtures further out than [matches] reaches. */
    suspend fun clubMatches(teamId: String): List<Event> {
        val today = LocalDate.now(ZoneOffset.UTC)
        val id = teamId.removePrefix("football:")
        return parseMatches(get("/teams/$id/matches?dateFrom=${today.minusDays(45)}&dateTo=${today.plusDays(75)}", Duration.ofHours(3), "club/$id"))
    }

    suspend fun table(league: League) = parseTable(get("/competitions/${league.code}/standings", Duration.ofMinutes(30)))
    suspend fun matchday(league: League, day: Int) =
        parseMatches(get("/competitions/${league.code}/matches?matchday=$day", Duration.ofMinutes(10)))

    suspend fun clubs(league: League): List<Pair<Team, String?>> =
        parseClubs(get("/competitions/${league.code}/teams", Duration.ofDays(14)))

    companion object {
        /** Listed without being followed. */
        private val headline = listOf("Premier League", "UEFA Champions League", "FIFA World Cup", "European Championship")

        private fun team(o: JSONObject): Team? {
            val name = o.text("shortName") ?: o.text("name") ?: return null
            return Team("football:" + o.optInt("id"), if (name == "Brighton Hove") "Brighton" else name, o.text("crest"))
        }

        fun parseMatches(json: String): List<Event> {
            val root = JSONObject(json)
            return root.objects("matches").mapNotNull { m ->
                val status = m.optString("status")
                val phase = when (status) {
                    "IN_PLAY", "PAUSED", "EXTRA_TIME", "PENALTY_SHOOTOUT" -> Phase.Live
                    "FINISHED", "AWARDED" -> Phase.Done
                    "CANCELLED" -> return@mapNotNull null
                    else -> Phase.Upcoming
                }
                val league = (m.optJSONObject("competition") ?: root.optJSONObject("competition"))?.text("name").orEmpty()
                    .replace("Primera Division", "La Liga").replace("Campeonato Brasileiro Série A", "Brasileirão")
                val full = m.optJSONObject("score")?.optJSONObject("fullTime")
                val note = when (status) {
                    "PAUSED" -> "$league, half-time"
                    "POSTPONED" -> "$league, postponed"
                    "SUSPENDED" -> "$league, suspended"
                    else -> league
                }
                Event(
                    id = "football-match:" + m.getInt("id"), sport = Sport.Football,
                    start = Instant.parse(m.getString("utcDate")), phase = phase, league = league, detail = note,
                    title = "To be decided",
                    home = m.optJSONObject("homeTeam")?.let(::team), away = m.optJSONObject("awayTeam")?.let(::team),
                    homeScore = full?.text("home").takeIf { phase != Phase.Upcoming },
                    awayScore = full?.text("away").takeIf { phase != Phase.Upcoming },
                    major = league in headline,
                )
            }.sortedBy { it.start }
        }

        fun parseTable(json: String): Table {
            val o = JSONObject(json)
            val groups = o.objects("standings").filter { it.optString("type") == "TOTAL" }.map { s ->
                // Outside group stages this field holds a filler such as "Matchday".
                s.text("group")?.takeIf { it.startsWith("Group", ignoreCase = true) } to s.objects("table").mapNotNull { r ->
                    TableRow(
                        r.optInt("position"), team(r.getJSONObject("team")) ?: return@mapNotNull null,
                        r.optInt("playedGames"), r.optInt("goalDifference"), r.optInt("points"),
                    )
                }
            }
            return Table(o.optJSONObject("season")?.optInt("currentMatchday")?.takeIf { it > 0 }, groups)
        }

        fun parseClubs(json: String): List<Pair<Team, String?>> =
            JSONObject(json).objects("teams").mapNotNull { o -> team(o)?.let { it to o.text("clubColors") } }
    }
}
