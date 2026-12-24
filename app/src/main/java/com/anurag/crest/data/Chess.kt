package com.anurag.crest.data

import com.anurag.crest.Event
import com.anurag.crest.Phase
import com.anurag.crest.Sport
import com.anurag.crest.Team
import org.json.JSONObject
import java.time.Duration
import java.time.Instant

data class Broadcast(
    val tourId: String, val name: String, val location: String?, val tier: Int,
    val roundId: String, val roundName: String, val start: Instant?, val phase: Phase, val image: String? = null,
) {
    val followId get() = "chess:$tourId"
    val team get() = Team(followId, name, image)
}

data class Round(val id: String, val name: String, val start: Instant?, val phase: Phase)
data class Side(val name: String, val title: String?, val rating: Int?)
data class Game(val id: String, val white: Side, val black: Side, val fen: String, val lastMove: String?, val status: String) {
    val whiteScore get() = status.score(0)
    val blackScore get() = status.score(1)
    private fun String.score(i: Int) = split("-", "–").takeIf { it.size == 2 }?.get(i)?.trim()?.replace("1/2", "½").orEmpty()
}

class Chess(private val net: Net) {
    private val api = "https://lichess.org/api/broadcast"

    suspend fun broadcasts() = parseTop(net.text("$api/top?page=1", Duration.ofMinutes(5)))
    suspend fun rounds(tourId: String) = parseTour(net.text("$api/$tourId", Duration.ofMinutes(10)))
    suspend fun games(tourId: String, roundId: String, live: Boolean) = parseGames(
        net.text("$api/$tourId/-/$roundId", if (live) Duration.ofSeconds(25) else Duration.ofMinutes(10))
    )

    companion object {
        private fun phase(r: JSONObject) = when {
            r.optBoolean("ongoing") -> Phase.Live
            r.optBoolean("finished") -> Phase.Done
            else -> Phase.Upcoming
        }
        private fun JSONObject.instant(key: String) = if (has(key)) Instant.ofEpochMilli(getLong(key)) else null

        /** "Big Open 2026 | Rapid | Open | Boards 1-30" is a tournament plus its section. */
        fun shortName(name: String) = name.split("|").map { it.trim() }.filter { !it.startsWith("Boards") }.joinToString(", ")

        private val clutter = Regex("""\b(FIDE|20\d\d|Championships?|International|Tournament)\b""")

        /** A name short enough for a headline, and the section left over: "World Rapid & Blitz" and "Rapid, Open". */
        fun nameParts(name: String): Pair<String, String> {
            val parts = name.split(", ", " - ", ": ").map { it.trim() }
            val short = clutter.replace(parts[0], "").replace(Regex(" +"), " ").trim()
            return short.ifEmpty { parts[0] } to parts.drop(1).filter { it.isNotEmpty() }.joinToString(", ")
        }

        fun parseTop(json: String): List<Broadcast> {
            val o = JSONObject(json)
            val past = o.optJSONObject("past")?.objects("currentPageResults").orEmpty()
            return (o.objects("active") + o.objects("upcoming") + past).map { b ->
                val t = b.getJSONObject("tour")
                val r = b.getJSONObject("round")
                Broadcast(
                    t.getString("id"), shortName(t.getString("name")), t.optJSONObject("info")?.text("location"),
                    t.optInt("tier"), r.getString("id"), r.getString("name"), r.instant("startsAt"), phase(r), t.text("image"),
                )
            }.distinctBy { it.tourId }
        }

        fun parseTour(json: String) = JSONObject(json).objects("rounds").map {
            Round(it.getString("id"), it.getString("name"), it.instant("startsAt"), phase(it))
        }

        fun parseGames(json: String) = JSONObject(json).objects("games").mapNotNull { g ->
            val p = g.objects("players").map { Side(it.optString("name"), it.text("title"), it.optInt("rating").takeIf { r -> r > 0 }) }
            if (p.size != 2) return@mapNotNull null
            Game(
                g.getString("id"), p[0], p[1], g.text("fen") ?: "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w",
                g.text("lastMove"), g.text("status") ?: "*",
            )
        }

        /** "Ritzerveld, Noah" becomes "Noah Ritzerveld". */
        fun displayName(name: String) = name.split(",", limit = 2).let { if (it.size == 2) it[1].trim() + " " + it[0].trim() else name }
        fun surname(name: String) = name.substringBefore(",").trim()

        fun events(list: List<Broadcast>): List<Event> = list.mapNotNull { b ->
            Event(
                id = b.followId, sport = Sport.Chess, start = b.start ?: return@mapNotNull null, phase = b.phase,
                league = "Chess", title = b.name, detail = b.roundName, follows = setOf(b.followId), major = b.tier >= 4,
            )
        }
    }
}
