package com.anurag.crest

import android.app.Application
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import coil.Coil
import coil.ImageLoader
import coil.request.ImageRequest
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
import okhttp3.OkHttpClient
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import kotlin.math.abs

sealed interface Route {
    data object Home : Route
    data class SportPage(val sport: Sport) : Route
    data class TeamPage(val team: Team) : Route
    data class LeagueMatches(val league: League, val matchday: Int) : Route
    data class Match(val event: Event) : Route
    data class Card(val card: Scorecard) : Route
    data class FullCard(val card: Scorecard) : Route
    data class ChessRound(val tourId: String, val name: String, val roundId: String, val live: Boolean) : Route
    data object Teams : Route
    data class AllTeams(val sport: Sport) : Route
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
    val looks = Looks(net, File(app.filesDir, "looks.json"))
    /** Fixtures and results of followed clubs, further out than [events] reaches. */
    private val clubs = mutableStateMapOf<String, List<Event>>()

    val stack = mutableStateListOf<Route>(Route.Home).apply { if (prefs.follows.isEmpty()) add(Route.Teams) }
    fun open(route: Route) { stack += route }
    fun back() { if (stack.size > 1) stack.removeAt(stack.lastIndex) }

    init {
        // Wikimedia refuses image requests that do not name the app.
        val http = OkHttpClient.Builder().addInterceptor { it.proceed(it.request().newBuilder().header("User-Agent", "Crest for Android").build()) }.build()
        Coil.setImageLoader(ImageLoader.Builder(app).okHttpClient(http).respectCacheHeaders(false).build())
    }

    /** Everything known about one team or tournament, oldest first. */
    fun eventsFor(id: String): List<Event> =
        if (id.startsWith("f1:")) events[Sport.F1].orEmpty()
        else (events.values.flatten() + clubs[id].orEmpty()).filter { id in it.follows }.distinctBy { it.id }.sortedBy { it.start }

    fun blocks(): List<Block> = Blocks.build(prefs.follows, now, ZoneId.systemDefault(), ::eventsFor)

    fun toggle(team: Team) {
        looks.learn(team)
        prefs.toggle(team)
        viewModelScope.launch { looks.save(); if (prefs.isFollowed(team.id)) prepare(team.id) }
    }

    /** Loads what a team's block and page need beyond the shared feeds. */
    suspend fun prepare(id: String) {
        if (id.startsWith("football:") && prefs.footballKey.isNotEmpty()) attempt {
            clubs[id] = football.clubMatches(id).onEach { e -> listOfNotNull(e.home, e.away).forEach(looks::learn) }
        }
        attempt { paint(id) }
    }

    private suspend fun attempt(block: suspend () -> Unit) { try { block() } catch (e: CancellationException) { throw e } catch (_: Exception) { } }

    /** Takes a color from the logo when none is known. */
    private suspend fun paint(id: String) {
        val url = looks.url(id)
        if (looks.hasColor(id) || url == null) return
        val app = getApplication<Application>()
        val result = Coil.imageLoader(app).execute(ImageRequest.Builder(app).data(url).size(160).allowHardware(false).build())
        val bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return
        (if (id.startsWith("chess:")) Looks.edge(bitmap) else Looks.dominant(bitmap))?.let { looks.learnColor(id, it); looks.save() }
    }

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
                    F1.events(list, last, now)
                } },
                launch { load(Sport.Chess) { Chess.events(chess.broadcasts().onEach { looks.learn(it.team) }) } },
                launch { loadKeyed(Sport.Football, prefs.footballKey) { football.matches(live(Sport.Football)) } },
                launch { loadKeyed(Sport.Cricket, prefs.cricketKey) { cricket.matches(live(Sport.Cricket)) } },
                launch {
                    try { cards = cricket.scorecards(); cardsError = null }
                    catch (e: CancellationException) { throw e }
                    catch (e: Exception) { cardsError = e.message ?: "Scorecards did not load." }
                },
            )
            all.forEach { it.join() }
            events.values.flatten().forEach { e -> listOfNotNull(e.home, e.away).forEach(looks::learn) }
            firstLoad = false
            attempt { f1.constructors().second.forEach { it.team?.let(looks::learn) } }
            attempt { looks.resolve() }
            learnColors()
            prefs.follows.map { launch { prepare(it.id) } }.forEach { it.join() }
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
        val wanted = prefs.follows.filter { it.id.startsWith("football:") && !looks.hasColor(it.id) }
            .flatMap { t -> eventsFor(t.id).map { it.league } }.toSet()
        League.entries.filter { it.matches in wanted }.take(2).forEach { attempt { clubs(it) } }
    }

    suspend fun clubs(league: League): List<Team> = football.clubs(league).map { (team, colors) ->
        looks.learn(team)
        TeamColors.fromNames(colors)?.let { looks.learnColor(team.id, it) }
        team
    }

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
            Sport.F1 -> open(Route.SportPage(Sport.F1))
            Sport.Chess -> openTournament(Team(e.id, e.title))
            Sport.Cricket -> open(cardFor(e)?.takeIf { e.phase == Phase.Done }?.let { Route.Card(it) } ?: Route.Match(e))
            Sport.Football -> open(Route.Match(e))
        }
    }

    fun openTeam(team: Team) = if (team.id.startsWith("chess:")) openTournament(team) else open(Route.TeamPage(team))

    private fun openTournament(team: Team) {
        viewModelScope.launch {
            val tour = team.id.removePrefix("chess:")
            val b = runCatching { chess.broadcasts() }.getOrNull()?.firstOrNull { it.tourId == tour }
            // A tournament that has left the front page still has its rounds.
            val round = b?.roundId ?: runCatching { chess.rounds(tour) }.getOrNull()?.let { all ->
                (all.lastOrNull { it.phase != Phase.Upcoming } ?: all.firstOrNull())?.id
            }
            if (round != null) open(Route.ChessRound(tour, team.name, round, b?.phase == Phase.Live))
        }
    }
}
