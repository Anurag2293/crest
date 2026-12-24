package com.anurag.crest.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anurag.crest.CrestModel
import com.anurag.crest.Event
import com.anurag.crest.Phase
import com.anurag.crest.Route
import com.anurag.crest.Sport
import com.anurag.crest.Team
import com.anurag.crest.data.League
import kotlinx.coroutines.CancellationException

/** Loads something for one screen. Null means still loading. */
@Composable
fun <T> load(vararg keys: Any?, block: suspend () -> T): State<Result<T>?> = produceState<Result<T>?>(null, *keys) {
    value = try { Result.success(block()) } catch (e: CancellationException) { throw e } catch (e: Exception) { value?.takeIf { it.isSuccess } ?: Result.failure(e) }
}

@Composable
fun FootballTab(model: CrestModel) {
    val p = LocalPalette.current
    var pick by rememberSaveable { mutableIntStateOf(0) }
    val league = League.entries[pick]
    val footballKey = model.prefs.footballKey
    fun followed(e: Event) = e.follows.any(model.prefs::isFollowed)

    if (footballKey.isEmpty()) {
        Column { Header("Football"); SportNotice(Sport.Football, model.errors[Sport.Football]) { model.open(Route.Settings) } }
        return
    }
    key(league) {
        val table by load(footballKey, model.now) { model.football.table(league) }
        val day = table?.getOrNull()?.matchday
        val matches by load(day, model.now) { if (day == null) null else model.football.matchday(league, day) }
        LaunchedEffect(league) { model.learnColors(league) }
        key(model.colorsVersion) {
            LazyColumn(Modifier.fillMaxSize(), contentPadding = TabBarSpace) {
                item { Header(league.label, day?.let { "Matchday $it" }) }
                item { Chips(League.entries.map { it.label }, pick, Modifier.padding(bottom = 8.dp)) { pick = it } }
                val error = table?.exceptionOrNull()
                if (table == null) item { Note("Getting ${league.label}.") }
                if (error != null) item { SportNotice(Sport.Football, error.message ?: "Something went wrong.") { model.open(Route.Settings) } }
                matches?.getOrNull()?.takeIf { it.isNotEmpty() }?.let { list ->
                    item { SkyBlock(list.map { Moment(it.start, it.copy(detail = if (it.detail == it.league) "" else it.detail.substringAfter(", "))) }, ::followed, model::openEvent) }
                }
                table?.getOrNull()?.groups?.forEach { (name, rows) ->
                    item { Section(name?.lowercase()?.replace('_', ' ')?.replaceFirstChar { it.uppercase() } ?: "Table") { Num("Pld", 34.dp, small = true); Num("GD", 40.dp, small = true); Num("Pts", 38.dp, small = true); Text("", Modifier.padding(start = 38.dp)) } }
                    items(rows, { "$name${it.team.id}" }) { r ->
                        val on = model.prefs.isFollowed(r.team.id)
                        Line(end = 8.dp) {
                            Num("${r.position}", 20.dp)
                            Shield(r.team.id, 22.dp)
                            Text(r.team.name, Modifier.weight(1f), color = p.ink, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Num("${r.played}", 34.dp); Num(if (r.goalDifference > 0) "+${r.goalDifference}" else "${r.goalDifference}".replace('-', '−'), 40.dp); Num("${r.points}", 38.dp, true)
                                Star(on, r.team.name, if (on) p.second else p.dim) { model.prefs.toggle(r.team) }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** One match: big shields, the score, and a way to follow either side. */
@Composable
fun MatchScreen(model: CrestModel, opened: Event) {
    val p = LocalPalette.current
    val e = model.events[opened.sport].orEmpty().firstOrNull { it.id == opened.id } ?: opened
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding()) {
        val state = when (e.phase) {
            Phase.Live -> "In play"
            Phase.Done -> "Finished"
            Phase.Upcoming -> "${e.start.day().relative()}, ${e.start.clock()}"
        }
        Header(state, "${e.league}\n${e.start.day()}, ${e.start.clock()}", back = model::back)
        if (e.home != null && e.away != null) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.Top) {
                Side(e.home, model, Modifier.weight(1f))
                if (e.homeScore != null) Text("${e.homeScore}–${e.awayScore}", Modifier.padding(top = 16.dp), color = p.ink, fontSize = 48.sp, lineHeight = 52.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-1).sp)
                Side(e.away, model, Modifier.weight(1f))
            }
        }
        if (e.sport == Sport.Cricket && e.phase != Phase.Upcoming) {
            e.detail.lines().forEach { Text(it, Modifier.padding(horizontal = 22.dp, vertical = 5.dp), color = p.ink, fontSize = 19.sp, lineHeight = 25.sp, fontWeight = FontWeight.SemiBold) }
            if (e.phase == Phase.Done) Note("The full scorecard usually arrives within a few days.")
        } else if (e.detail != e.league) Text(e.detail, Modifier.padding(horizontal = 22.dp), color = p.dim)
    }
}

@Composable
private fun Side(team: Team, model: CrestModel, modifier: Modifier) = Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
    val p = LocalPalette.current
    Shield(team.id, 72.dp)
    Text(team.name, Modifier.padding(top = 4.dp), color = p.ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
    val on = model.prefs.isFollowed(team.id)
    Star(on, team.name, if (on) p.second else p.dim) { model.prefs.toggle(team) }
}
