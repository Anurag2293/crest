package com.anurag.crest.data

import com.anurag.crest.Event
import com.anurag.crest.Phase
import com.anurag.crest.Sport
import com.anurag.crest.Team
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.IOException
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.UUID
import java.util.zip.ZipInputStream
import kotlin.math.abs

data class Batter(val name: String, val runs: Int, val balls: Int, val fours: Int, val sixes: Int, val out: String?)
data class Bowler(val name: String, val balls: Int, val runs: Int, val wickets: Int)
data class Innings(
    val team: String, val runs: Int, val wickets: Int, val balls: Int, val declared: Boolean,
    /** Total runs and wickets at the end of each over. */
    val byOver: List<Pair<Int, Int>>,
    val batting: List<Batter>, val bowling: List<Bowler>,
) {
    val score get() = (if (wickets == 10) "$runs" else "$runs/$wickets") + if (declared) "d" else ""
    val overs get() = overs(balls)
}
data class Scorecard(
    val id: String,
    /** First and last day of play. */
    val start: LocalDate, val date: LocalDate,
    val competition: String, val kind: String, val women: Boolean, val venue: String,
    val teams: List<String>, val result: String, val innings: List<Innings>,
) { val international get() = kind in listOf("Test", "ODI", "T20I") }

fun overs(balls: Int) = if (balls % 6 == 0) "${balls / 6}" else "${balls / 6}.${balls % 6}"
fun cricketTeam(name: String, logo: String? = null) = Team("cricket:" + name.trim().lowercase(), name.trim(), logo)

class Cricket(private val net: Net, private val key: () -> String) {
    private val cacheKey = "cricapi/cricScore"

    /** One request returns every current match, so 100 a day covers several hours of live play. */
    suspend fun matches(live: Boolean): List<Event> {
        // CricketData answers a malformed key with a server error, so catch it here.
        if (!looksLikeKey(key())) throw IOException(KEY_REJECTED)
        val json = net.text(
            "https://api.cricapi.com/v1/cricScore?apikey=${key()}", Duration.ofMinutes(if (live) 5 else 30), cacheKey = cacheKey,
        )
        return try {
            parseScores(json)
        } catch (e: IOException) {
            net.forget(cacheKey)
            throw e
        }
    }

    private var parsed: Pair<ByteArray, List<Scorecard>>? = null

    suspend fun scorecards(): List<Scorecard> {
        val zip = net.bytes("https://cricsheet.org/downloads/recently_added_7_json.zip", Duration.ofHours(8))
        parsed?.let { if (it.first.contentEquals(zip)) return it.second }
        return readZip(zip).also { parsed = zip to it }
    }

    companion object {
        /** Franchise leagues listed next to internationals. */
        private val majorLeagues = listOf(
            "Indian Premier League", "Big Bash League", "Pakistan Super League", "The Hundred", "SA20", "Women's Premier League",
            "Caribbean Premier League", "Major League Cricket", "International League T20",
        )
        val nations = listOf(
            "Afghanistan", "Australia", "Bangladesh", "England", "India", "Ireland", "New Zealand", "Pakistan",
            "South Africa", "Sri Lanka", "West Indies", "Zimbabwe",
        )

        private val over = Regex("""\b(won by|won the (super over|match)|match (drawn|tied|abandoned)|no result)\b""", RegexOption.IGNORE_CASE)

        fun looksLikeKey(key: String) = runCatching { UUID.fromString(key) }.isSuccess

        fun parseScores(json: String): List<Event> {
            val o = JSONObject(json)
            if (o.optString("status") != "success") {
                val reason = o.text("reason") ?: "CricketData sent no scores."
                throw IOException(if (reason.contains("invalid", ignoreCase = true)) KEY_REJECTED else reason)
            }
            return o.objects("data").mapNotNull { m ->
                val home = m.text("t1")?.let { teamName(it, m.text("t1img")) } ?: return@mapNotNull null
                val away = m.text("t2")?.let { teamName(it, m.text("t2img")) } ?: return@mapNotNull null
                if (home.name == "Tbc" || away.name == "Tbc") return@mapNotNull null
                val start = LocalDateTime.parse(m.getString("dateTimeGMT")).toInstant(ZoneOffset.UTC)
                val phase = when (m.optString("ms")) {
                    // The feed can call a match live well after its status gives the result.
                    "live" -> if (over.containsMatchIn(m.optString("status"))) Phase.Done else Phase.Live
                    "result" -> Phase.Done
                    else -> Phase.Upcoming
                }
                val series = m.text("series").orEmpty()
                val scores = listOfNotNull(m.text("t1s")?.let { "${home.name} $it" }, m.text("t2s")?.let { "${away.name} $it" })
                val national = nations.any { home.name.startsWith(it) } && nations.any { away.name.startsWith(it) }
                // The feed calls every 50-over match an ODI and every long match a Test, domestic ones included.
                val kind = when (m.optString("matchType").lowercase()) {
                    "test" -> if (national) "Test" else "First-class"
                    "odi" -> if (national) "ODI" else "One-day"
                    "t20", "t20i" -> if (national) "T20I" else "T20"
                    else -> ""
                }
                Event(
                    id = "cricket-match:" + m.getString("id"), sport = Sport.Cricket, start = start, phase = phase,
                    league = series.ifEmpty { "Cricket" }, home = home, away = away,
                    detail = if (phase == Phase.Upcoming) listOf(kind, series).filter { it.isNotEmpty() }.joinToString(", ")
                    else (scores + listOfNotNull(m.text("status"))).joinToString("\n"),
                    homeScore = m.text("t1s"), awayScore = m.text("t2s"), status = m.text("status").orEmpty().takeIf { phase != Phase.Upcoming }.orEmpty(),
                    major = national || majorLeagues.any { it in series },
                )
            }.sortedBy { it.start }
        }

        /** "India [IND]" becomes India. */
        private fun teamName(raw: String, image: String?) = cricketTeam(raw.substringBefore(" ["), image?.replace("w=48", "w=512"))

        /**
         * The scorecard of this very match. The same sides often meet again within days, so the day and the scores must both fit.
         * Cricsheet dates are local to the ground and the feed's are UTC, which can put them a day apart.
         */
        fun cardFor(e: Event, cards: List<Scorecard>): Scorecard? {
            val day = e.start.atZone(ZoneOffset.UTC).toLocalDate().toEpochDay()
            fun gap(c: Scorecard) = abs(c.start.toEpochDay() - day)
            return cards.filter { c ->
                val teams = c.teams.associateBy { cricketTeam(it + if (c.women) " women" else "").id }
                teams.keys == e.follows && gap(c) <= 1 && teams.all { (id, name) ->
                    val innings = c.innings.filter { it.team == name }
                    val runs = e.scoreOf(id)?.takeWhile(Char::isDigit)?.toIntOrNull()
                    runs == null || innings.size != 1 || innings[0].runs == runs
                }
            }.minByOrNull(::gap)
        }

        fun readZip(zip: ByteArray): List<Scorecard> {
            val cards = mutableListOf<Scorecard>()
            ZipInputStream(ByteArrayInputStream(zip)).use { z ->
                generateSequence { z.nextEntry }.filter { it.name.endsWith(".json") }.forEach { entry ->
                    val json = String(z.readBytes())
                    // One odd file must not hide the rest.
                    runCatching { parseCard(entry.name.removeSuffix(".json"), json) }.onSuccess(cards::add)
                }
            }
            return cards.sortedByDescending { it.date }
        }

        fun parseCard(id: String, json: String): Scorecard {
            val o = JSONObject(json)
            val info = o.getJSONObject("info")
            val teams = info.getJSONArray("teams").strings()
            val nationalSides = info.optString("team_type") == "international"
            val type = info.getString("match_type")
            val event = info.optJSONObject("event")
            val number = event?.optInt("match_number") ?: 0
            val kind = when (type) { "T20", "IT20" -> if (nationalSides) "T20I" else "T20"; "MDM" -> "First-class"; "ODM" -> "One-day"; else -> type }
            val venue = info.optString("venue").let { v ->
                val city = info.text("city")
                if (city == null || city in v) v else "$v, $city"
            }
            val dates = info.getJSONArray("dates").strings().map(LocalDate::parse)
            return Scorecard(
                id = id, start = dates.first(), date = dates.last(),
                competition = event?.text("name")?.let { if (number > 0) "$it, match $number" else it } ?: kind,
                kind = kind, women = info.optString("gender") == "female", venue = venue, teams = teams,
                result = result(info.getJSONObject("outcome")),
                innings = o.objects("innings").filter { !it.optBoolean("super_over") }.map { innings(it, teams) },
            )
        }

        private fun result(o: JSONObject): String {
            val winner = o.text("winner")
                ?: o.text("eliminator")?.let { return "$it won the super over" }
                ?: return when (o.optString("result")) { "draw" -> "Match drawn"; "tie" -> "Match tied"; else -> "No result" }
            val by = o.optJSONObject("by")
            fun n(count: Int, word: String) = "$count $word" + if (count == 1) "" else "s"
            val margin = listOfNotNull(
                by?.optInt("innings")?.takeIf { it > 0 }?.let { "an innings" },
                by?.optInt("runs")?.takeIf { it > 0 }?.let { n(it, "run") },
                by?.optInt("wickets")?.takeIf { it > 0 }?.let { n(it, "wicket") },
            ).joinToString(" and ")
            val method = o.text("method")?.let { " ($it)" }.orEmpty()
            return "$winner won" + (if (margin.isEmpty()) "" else " by $margin") + method
        }

        private class Bat { var runs = 0; var balls = 0; var fours = 0; var sixes = 0; var out: String? = null }
        private class Bowl { var balls = 0; var runs = 0; var wickets = 0 }

        private fun innings(o: JSONObject, teams: List<String>): Innings {
            val bat = LinkedHashMap<String, Bat>()
            val bowl = LinkedHashMap<String, Bowl>()
            val byOver = mutableListOf<Pair<Int, Int>>()
            var runs = 0; var wickets = 0; var balls = 0
            for (penalty in listOf("pre", "post")) runs += o.optJSONObject("penalty_runs")?.optInt(penalty) ?: 0
            for (over in o.objects("overs")) {
                for (d in over.objects("deliveries")) {
                    val r = d.getJSONObject("runs")
                    val extras = d.optJSONObject("extras")
                    val wide = extras?.has("wides") == true
                    val noBall = extras?.has("noballs") == true
                    val batter = bat.getOrPut(d.getString("batter")) { Bat() }
                    bat.getOrPut(d.getString("non_striker")) { Bat() }
                    val scored = r.getInt("batter")
                    batter.runs += scored
                    if (!wide) batter.balls++
                    if (!r.optBoolean("non_boundary")) { if (scored == 4) batter.fours++; if (scored == 6) batter.sixes++ }
                    runs += r.getInt("total")
                    val b = bowl.getOrPut(d.getString("bowler")) { Bowl() }
                    b.runs += r.getInt("total") - (extras?.optInt("byes") ?: 0) - (extras?.optInt("legbyes") ?: 0) - (extras?.optInt("penalty") ?: 0)
                    if (!wide && !noBall) { b.balls++; balls++ }
                    for (w in d.objects("wickets")) {
                        val how = w.getString("kind")
                        val gone = bat.getOrPut(w.getString("player_out")) { Bat() }
                        if (how.startsWith("retired") && how != "retired out") { gone.out = how; continue }
                        wickets++
                        if (how !in listOf("run out", "retired out", "obstructing the field", "timed out")) b.wickets++
                        val fielder = (w.optJSONArray("fielders") ?: JSONArray()).objects().firstNotNullOfOrNull { it.text("name") }
                        gone.out = when (how) {
                            "caught" -> "c ${fielder ?: "sub"} b ${d.getString("bowler")}"
                            "caught and bowled" -> "c & b ${d.getString("bowler")}"
                            "bowled" -> "b ${d.getString("bowler")}"
                            "lbw" -> "lbw b ${d.getString("bowler")}"
                            "stumped" -> "st ${fielder.orEmpty()} b ${d.getString("bowler")}"
                            "run out" -> "run out" + fielder?.let { " ($it)" }.orEmpty()
                            else -> how
                        }
                    }
                }
                byOver += runs to wickets
            }
            return Innings(
                teams.firstOrNull { it == o.getString("team") } ?: o.getString("team"), runs, wickets, balls, o.optBoolean("declared"), byOver,
                bat.map { (n, b) -> Batter(n, b.runs, b.balls, b.fours, b.sixes, b.out) },
                bowl.map { (n, b) -> Bowler(n, b.balls, b.runs, b.wickets) },
            )
        }
    }
}
