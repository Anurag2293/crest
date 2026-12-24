package com.anurag.crest

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.anurag.crest.data.Chess
import com.anurag.crest.data.Cricket
import com.anurag.crest.data.F1
import com.anurag.crest.data.Football
import com.anurag.crest.data.League
import com.anurag.crest.data.Net
import com.anurag.crest.data.Scorecard
import com.anurag.crest.data.Weekend
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlin.math.abs

sealed interface Route {
    data class Tab(val sport: Sport?) : Route
    data class Match(val event: Event) : Route
    data class Card(val card: Scorecard) : Route
    data class ChessRound(val tourId: String, val name: String, val roundId: String, val live: Boolean) : Route
    data object Follow : Route
    data object Settings : Route
}

/** A sport that cannot show anything until its key is entered. */
const val NEEDS_KEY = "needs-key"

class CrestModel(app: Application) : AndroidViewModel(app) {
    val prefs = Prefs(app)
    private val net = Net(File(app.cacheDir, "http"))
    val f1 = F1(net)
    val chess = Chess(net)
    val football = Football(net) { prefs.footballKey }
    val cricket = Cricket(net) { prefs.cricketKey }

    val events = mutableStateMapOf<Sport, List<Event>>()
    val errors = mutableStateMapOf<Sport, String>()
    var weekends by mutableStateOf<List<Weekend>>(emptyList()); private set
    var cards by mutableStateOf<List<Scorecard>>(emptyList()); private set
    var cardsError by mutableStateOf<String?>(null); private set
    var now by mutableStateOf<Instant>(Instant.now()); private set
    var firstLoad by mutableStateOf(true); private set
    /** Changes when club colors arrive, so shields redraw. */
    var colorsVersion by mutableStateOf(0); private set

    val stack = mutableStateListOf<Route>(Route.Tab(null))
    fun open(route: Route) { stack += route }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) else stack[0] = Route.Tab(null) }
    fun tab(sport: Sport?) { stack.clear(); stack += Route.Tab(sport) }

    private var job: Job? = null

    /** Cheap to call every minute: each source decides whether its cached copy is still fresh. */
    fun refresh() {
        now = Instant.now()
        if (job?.isActive == true) return
        job = viewModelScope.launch {
            val all = listOf(
                launch { load(Sport.F1) {
                    val list = f1.weekends(now)
                    weekends = list
                    val last = runCatching { f1.lastRace() }.getOrNull()
                    val teams = prefs.follows.map { it.id }.filter { it.startsWith("f1:") }.toSet()
                    F1.events(list, last, teams + "f1", now)
                } },
                launch { load(Sport.Chess) { Chess.events(chess.broadcasts()) } },
                launch { loadKeyed(Sport.Football, prefs.footballKey) { football.matches(live(Sport.Football)) } },
                launch { loadKeyed(Sport.Cricket, prefs.cricketKey) { cricket.matches(live(Sport.Cricket)) } },
                launch {
                    try { cards = cricket.scorecards(); cardsError = null }
                    catch (e: CancellationException) { throw e }
                    catch (e: Exception) { cardsError = e.message ?: "Scorecards did not load." }
                },
            )
            all.forEach { it.join() }
            firstLoad = false
            learnColors()
        }
    }

    /** True when a match is on, or should have started, so its score is worth asking for often. */
    private fun live(sport: Sport) = events[sport].orEmpty().any {
        it.phase == Phase.Live || (it.phase == Phase.Upcoming && it.start < now && it.start > now.minusSeconds(3 * 3600))
    }

    private suspend fun loadKeyed(sport: Sport, key: String, block: suspend () -> List<Event>) {
        if (key.isEmpty()) { events.remove(sport); errors[sport] = NEEDS_KEY } else load(sport, block)
    }

    private suspend fun load(sport: Sport, block: suspend () -> List<Event>) {
        try {
            events[sport] = block()
            errors.remove(sport)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errors[sport] = e.message ?: "Something went wrong."
        }
    }

    /** Club colors come one league at a time, to stay inside ten requests a minute. */
    private suspend fun learnColors() {
        if (prefs.footballKey.isEmpty()) return
        val wanted = events[Sport.Football].orEmpty()
            .filter { e -> listOfNotNull(e.home, e.away).any { !Liveries.hasColors(it.id) } }.map { it.league }.toSet()
        League.entries.filter { it.label in wanted || (it == League.ChampionsLeague && "UEFA Champions League" in wanted) }
            .take(3).forEach { learnColors(it) }
    }

    suspend fun learnColors(league: League): List<Team> = try {
        val clubs = football.clubs(league)
        clubs.forEach { (team, colors) -> Liveries.learn(team.id, colors) }
        colorsVersion++
        clubs.map { it.first }
    } catch (e: CancellationException) { throw e } catch (e: Exception) { emptyList() }

    /** Cricsheet publishes full scorecards a few days late; this finds the one for a finished match. */
    fun cardFor(e: Event): Scorecard? {
        val teams = setOf(e.home?.name?.lowercase(), e.away?.name?.lowercase())
        val start = e.start.atZone(ZoneOffset.UTC).toLocalDate()
        return cards.firstOrNull { c ->
            c.teams.map { (it + if (c.women) " women" else "").lowercase() }.toSet() == teams && near(c.date, start)
        }
    }
    private fun near(a: LocalDate, b: LocalDate) = abs(a.toEpochDay() - b.toEpochDay()) <= 5

    fun openEvent(e: Event) {
        when (e.sport) {
            Sport.F1 -> tab(Sport.F1)
            Sport.Chess -> viewModelScope.launch {
                val b = runCatching { chess.broadcasts() }.getOrNull()?.firstOrNull { it.followId == e.id }
                if (b != null) open(Route.ChessRound(b.tourId, b.name, b.roundId, b.phase == Phase.Live))
            }
            Sport.Cricket -> open(cardFor(e)?.takeIf { e.phase == Phase.Done }?.let { Route.Card(it) } ?: Route.Match(e))
            Sport.Football -> open(Route.Match(e))
        }
    }
}
