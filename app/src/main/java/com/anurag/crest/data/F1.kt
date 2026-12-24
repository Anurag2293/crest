package com.anurag.crest.data

import com.anurag.crest.Event
import com.anurag.crest.Phase
import com.anurag.crest.Sport
import com.anurag.crest.Team
import org.json.JSONObject
import java.net.URLDecoder
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

data class Session(val name: String, val start: Instant, val length: Duration) {
    val end: Instant get() = start + length
}
data class Weekend(val name: String, val location: String, val round: Int, val sessions: List<Session>)
data class Standing(val position: String, val name: String, val team: Team?, val points: String)
data class RaceResult(val race: String, val start: Instant?, val rows: List<Finish>)
data class Finish(val position: String, val name: String, val team: Team, val time: String)

class F1(private val net: Net) {
    private val api = "https://api.jolpi.ca/ergast/f1"
    private val hour = Duration.ofHours(1)

    suspend fun weekends(now: Instant): List<Weekend> {
        val year = now.atZone(ZoneId.systemDefault()).year
        val thisYear = calendar(year)
        // Next year's calendar is published late in the season, so its absence is normal.
        val nextYear = runCatching { calendar(year + 1) }.getOrDefault(emptyList())
        return thisYear + nextYear
    }

    private suspend fun calendar(year: Int) = parseCalendar(
        net.text("https://raw.githubusercontent.com/sportstimes/f1/main/_db/f1/$year.json", Duration.ofHours(12))
    )

    /** Standings of the current season, or of last season until the first race of this one. */
    suspend fun drivers(): Pair<String, List<Standing>> = standings("driverstandings", ::parseDrivers)
    suspend fun constructors(): Pair<String, List<Standing>> = standings("constructorstandings", ::parseConstructors)

    private suspend fun standings(path: String, parse: (String) -> List<Standing>): Pair<String, List<Standing>> {
        val year = Instant.now().atZone(ZoneId.of("UTC")).year
        for (season in listOf(year, year - 1)) {
            val rows = parse(net.text("$api/$season/$path/?limit=100", hour))
            if (rows.isNotEmpty()) return season.toString() to rows
        }
        return year.toString() to emptyList()
    }

    suspend fun lastRace(): RaceResult? {
        val year = Instant.now().atZone(ZoneId.of("UTC")).year
        for (season in listOf(year, year - 1)) {
            parseResult(net.text("$api/$season/last/results/?limit=100", Duration.ofMinutes(20)))?.let { return it }
        }
        return null
    }

    companion object {
        private val names = mapOf(
            "fp1" to "Practice 1", "fp2" to "Practice 2", "fp3" to "Practice 3", "practice" to "Practice",
            "qualifying" to "Qualifying", "sprintQualifying" to "Sprint qualifying", "sprint" to "Sprint", "gp" to "Race",
        )

        fun parseCalendar(json: String): List<Weekend> = JSONObject(json).objects("races")
            .filter { !it.optBoolean("canceled") }
            .map { r ->
                val s = r.getJSONObject("sessions")
                val onlyPractice = !s.has("fp2")
                val sessions = s.keys().asSequence().mapNotNull { key ->
                    val start = s.text(key)?.let { runCatching { Instant.parse(it) }.getOrNull() } ?: return@mapNotNull null
                    val name = if (key == "fp1" && onlyPractice) "Practice" else names[key] ?: key
                    Session(name, start, Duration.ofMinutes(if (key == "gp") 120 else 60))
                }.sortedBy { it.start }.toList()
                Weekend(r.getString("name"), r.getString("location"), r.getInt("round"), sessions)
            }.filter { it.sessions.isNotEmpty() }

        private fun table(json: String, list: String) = JSONObject(json).getJSONObject("MRData")
            .getJSONObject("StandingsTable").objects("StandingsLists").firstOrNull()?.objects(list).orEmpty()

        private fun team(c: JSONObject) = Team(
            "f1:" + c.getString("constructorId"), c.getString("name").removeSuffix(" F1 Team"),
            c.text("url")?.takeIf { "/wiki/" in it }?.let { "wiki:" + URLDecoder.decode(it.substringAfter("/wiki/"), "UTF-8").replace('_', ' ') },
        )
        private fun driver(d: JSONObject) = d.getString("givenName") + " " + d.getString("familyName")

        fun parseDrivers(json: String) = table(json, "DriverStandings").map {
            Standing(
                it.optString("positionText"), driver(it.getJSONObject("Driver")),
                it.objects("Constructors").lastOrNull()?.let(::team), it.getString("points"),
            )
        }

        fun parseConstructors(json: String) = table(json, "ConstructorStandings").map {
            val t = team(it.getJSONObject("Constructor"))
            Standing(it.optString("positionText"), t.name, t, it.getString("points"))
        }

        fun parseResult(json: String): RaceResult? {
            val race = JSONObject(json).getJSONObject("MRData").getJSONObject("RaceTable").objects("Races").firstOrNull()
                ?: return null
            val start = race.text("time")?.let { Instant.parse(race.getString("date") + "T" + it) }
            return RaceResult(race.getString("raceName"), start, race.objects("Results").map {
                val status = it.optString("status")
                Finish(
                    it.optString("positionText"), driver(it.getJSONObject("Driver")), team(it.getJSONObject("Constructor")),
                    it.optJSONObject("Time")?.text("time") ?: status,
                )
            })
        }

        fun events(weekends: List<Weekend>, last: RaceResult?, now: Instant): List<Event> =
            weekends.flatMap { w ->
                w.sessions.map { s ->
                    val phase = when {
                        now < s.start -> Phase.Upcoming
                        now < s.end -> Phase.Live
                        else -> Phase.Done
                    }
                    val winner = last?.takeIf { s.name == "Race" && it.start == s.start }?.rows?.firstOrNull()
                    Event(
                        id = "f1:${s.start}", sport = Sport.F1, start = s.start, phase = phase,
                        league = "Formula 1", title = "${w.name} Grand Prix",
                        detail = if (winner != null) "${winner.name} won" else s.name,
                        major = !s.name.startsWith("Practice"),
                    )
                }
            }
    }
}
