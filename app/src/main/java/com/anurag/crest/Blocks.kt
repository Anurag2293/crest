package com.anurag.crest

import com.anurag.crest.data.Chess
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** One followed team on the home screen: a name or score, and a line or two under it. */
data class Block(
    val team: Team, val event: Event?, val label: String?, val headline: String, val lines: List<String>, val live: Boolean = false,
)

object Blocks {
    /** Long enough that a match played overnight is still there in the morning. */
    private val fresh = Duration.ofHours(16)

    /** Live first, then fresh results, then whoever plays next. */
    fun build(teams: List<Team>, now: Instant, zone: ZoneId, events: (String) -> List<Event>): List<Block> =
        teams.map { of(it, events(it.id), now, zone) }.sortedWith(
            compareBy<Block> { it.rank() }.thenBy {
                val at = it.event?.start?.epochSecond ?: 0
                if (it.event?.phase == Phase.Done) -at else at
            }
        )

    private fun Block.rank() = when (event?.phase) { Phase.Live -> 0; Phase.Done -> 1; Phase.Upcoming -> 2; null -> 3 }

    fun of(team: Team, events: List<Event>, now: Instant, zone: ZoneId): Block {
        val live = events.firstOrNull { it.phase == Phase.Live }
        val next = next(events, now)
        val done = last(events)?.takeIf { it.start > now - fresh }?.takeUnless { next != null && next.start < now + Duration.ofHours(2) }
        val event = live ?: done ?: next ?: return Block(team, null, null, shortName(team), emptyList())
        return when (event.sport) {
            Sport.Football, Sport.Cricket -> match(team, event, now, zone)
            Sport.Chess -> chess(team, event, now, zone)
            Sport.F1 -> race(team, event, now, zone)
        }
    }

    fun next(events: List<Event>, now: Instant) = events
        .filter { it.phase == Phase.Upcoming && it.start > now - Duration.ofHours(3) && "postponed" !in it.detail }.minByOrNull { it.start }

    /** The latest finished event. In Formula 1 only a race with a known winner counts. */
    fun last(events: List<Event>) = events
        .filter { it.phase == Phase.Done && (it.sport != Sport.F1 || it.detail.endsWith(" won")) }.maxByOrNull { it.start }

    private fun match(team: Team, e: Event, now: Instant, zone: ZoneId): Block {
        val opponent = opponent(team.id, e)
        val own = e.scoreOf(team.id)
        val live = e.phase == Phase.Live
        if (e.phase == Phase.Upcoming) return Block(team, e, null, team.name, listOf(opponent, e.start.moment(now, zone)))
        val label = "${team.name}, ${if (live) "live" else "finished"}"
        if (e.sport == Sport.Football) {
            val score = if (own == null) team.name else "$own–${e.scoreOf(e.other(team.id)?.id.orEmpty())}"
            return Block(team, e, label, score, listOf(if (live) opponent else result(team.id, e)), live)
        }
        val theirs = e.other(team.id)?.let { o -> e.scoreOf(o.id)?.let { "${o.name} $it" } }
        return if (own == null) Block(team, e, label, team.name, listOfNotNull(theirs, e.status.ifEmpty { opponent }), live)
        else Block(team, e, label, own.substringBefore(" ("), listOf(e.status.ifEmpty { theirs ?: opponent }), live)
    }

    /** "at Fulham" for an away match. Cricket feeds do not say who is at home. */
    fun opponent(id: String, e: Event) =
        (if (e.sport == Sport.Football && e.away?.id == id) "at " else "vs ") + (e.other(id)?.name ?: "an opponent to be decided")

    /** "Beat Man United", "Lost to Leeds" or "Drew with Chelsea". */
    fun result(id: String, e: Event): String {
        val other = e.other(id)
        val name = other?.name.orEmpty()
        val own = e.scoreOf(id)?.toIntOrNull()
        val theirs = other?.let { e.scoreOf(it.id) }?.toIntOrNull()
        return when {
            own == null || theirs == null -> "vs $name"
            own > theirs -> "Beat $name"
            own < theirs -> "Lost to $name"
            else -> "Drew with $name"
        }
    }

    private fun chess(team: Team, e: Event, now: Instant, zone: ZoneId): Block {
        val round = listOf(Chess.nameParts(team.name).second, e.detail).filter { it.isNotEmpty() }.joinToString(", ")
        val at = when (e.phase) { Phase.Live -> null; Phase.Done -> "Finished"; Phase.Upcoming -> e.start.moment(now, zone) }
        return Block(team, e, if (e.phase == Phase.Live) "Live" else null, shortName(team), listOfNotNull(round, at), e.phase == Phase.Live)
    }

    private fun race(team: Team, e: Event, now: Instant, zone: ZoneId): Block {
        val place = e.title.removeSuffix(" Grand Prix")
        val at = e.start.moment(now, zone)
        return when {
            e.phase == Phase.Live -> Block(team, e, "${team.name}, live", e.detail, listOf(e.title), true)
            e.phase == Phase.Done -> Block(team, e, null, team.name, listOf(e.detail, e.title))
            at.startsWith("In ") -> Block(team, e, null, team.name, listOf("$place, ${at.inline()}"))
            else -> Block(team, e, null, team.name, listOf("$place, ${e.detail.lowercase()}", at))
        }
    }

    fun shortName(team: Team) = if (team.id.startsWith("chess:")) Chess.nameParts(team.name).first else team.name
}
