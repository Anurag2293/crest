package com.anurag.crest.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anurag.crest.CrestModel
import com.anurag.crest.Event
import com.anurag.crest.Phase
import com.anurag.crest.Route
import com.anurag.crest.Sport
import com.anurag.crest.data.Cricket
import com.anurag.crest.data.League
import com.anurag.crest.data.Scorecard
import com.anurag.crest.data.cricketTeam

@Composable
fun bottomSpace() = PaddingValues(bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding())

/** Your teams first, then everything else in the sport. */
@Composable
fun SportScreen(model: CrestModel, sport: Sport) = Page(sport.color) {
    val mine = model.prefs.follows.filter { sportOf(it.id) == sport }
    // Read here so the list below follows the state.
    val events = model.events[sport].orEmpty()
    val error = model.errors[sport]
    var league by rememberSaveable { mutableIntStateOf(0) }
    val table by load(sport, league, model.prefs.footballKey, model.now) { if (sport == Sport.Football && model.prefs.footballKey.isNotEmpty()) model.football.table(League.entries[league]) else null }
    var view by rememberSaveable { mutableIntStateOf(0) }
    val f1 = sport == Sport.F1
    val drivers by load(f1, model.now) { if (f1) model.f1.drivers() else null }
    val constructors by load(f1, model.now) { if (f1) model.f1.constructors() else null }
    val race by load(f1, model.now) { if (f1) model.f1.lastRace() else null }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = bottomSpace()) {
        item { TopBar(model::back) }
        item { Big(sport.label, 80, Modifier.padding(start = Edge, end = Edge, bottom = 22.dp)) }
        if (sport != Sport.F1) items(mine, { "mine ${it.id}" }) { NextRow(model, it) }
        item { SportNotice(sport, error) { model.open(Route.Settings) } }
        when (sport) {
            Sport.Football -> if (model.prefs.footballKey.isNotEmpty()) {
                item { Chips(League.entries.map { it.label }, league, Modifier.padding(top = 14.dp, bottom = 10.dp)) { league = it } }
                val t = table?.getOrNull()
                if (table == null) item { Note("Getting the table.") }
                if (table?.isFailure == true) item { Note(table?.exceptionOrNull()?.message ?: "The table did not load.") }
                t?.matchday?.let { day -> item { Line({ model.open(Route.LeagueMatches(League.entries[league], day)) }, rule = false) { Cond("All matches", 30) } } }
                t?.groups?.forEach { (name, rows) ->
                    if (name != null) item { Section(name.lowercase().replace('_', ' ').replaceFirstChar { it.uppercase() }) }
                    items(rows, { "$name${it.team.id}" }) { r ->
                        BarRow(r.team, r.team.name, "${r.points}", r.points / rows.first().points.coerceAtLeast(1).toFloat(), model.prefs.isFollowed(r.team.id)) { model.openTeam(r.team) }
                    }
                }
            }
            Sport.Cricket -> {
                fun followed(e: Event) = e.follows.any(model.prefs::isFollowed)
                val live = events.filter { it.phase == Phase.Live && !followed(it) }.sortedWith(compareBy({ !it.major }, { it.start }))
                val next = events.filter { it.phase == Phase.Upcoming && it.start > model.now.minusSeconds(7200) && (it.major || followed(it)) }.take(8)
                val done = events.filter { it.phase == Phase.Done && (it.major || followed(it)) && model.cardFor(it) == null }.sortedByDescending { it.start }.take(4)
                val cards = model.cards.sortedWith(compareByDescending<Scorecard> { c -> c.teams.any { model.prefs.isFollowed(cricketTeam(it).id) } }
                    .thenByDescending { c -> c.international && c.teams.any { it in Cricket.nations } }.thenByDescending { it.date }).take(12)
                if (live.isNotEmpty()) { item { Section("Live") }; items(live, { it.id }) { EventRow(it, model) } }
                if (next.isNotEmpty()) { item { Section("Coming up") }; items(next, { it.id }) { EventRow(it, model) } }
                if (done.isNotEmpty() || cards.isNotEmpty()) item { Section("Results") }
                items(done, { it.id }) { EventRow(it, model) }
                items(cards, { "card${it.id}" }) { CardRow(it, model) }
                if (cards.isEmpty() && done.isEmpty()) item { Note(model.cardsError ?: if (model.firstLoad) "Getting results." else "No results this week.") }
            }
            Sport.Chess -> for ((phase, title) in listOf(Phase.Live to "Being played", Phase.Upcoming to "Next rounds", Phase.Done to "Finished rounds")) {
                val group = events.filter { it.phase == phase && !model.prefs.isFollowed(it.id) }.sortedWith(compareBy<Event> { phase != Phase.Upcoming && !it.major }.thenBy { if (phase == Phase.Upcoming) it.start.epochSecond else -it.start.epochSecond })
                if (group.isEmpty()) continue
                item { Section(title) }
                items(group, { it.id }) { EventRow(it, model) }
            }
            Sport.F1 -> {
                item { NextWeekend(model) }
                item { Chips(listOf("Drivers", "Constructors", "Last race"), view, Modifier.padding(top = 26.dp, bottom = 8.dp)) { view = it } }
                if (view < 2) {
                    val list = (if (view == 0) drivers else constructors)?.getOrNull()
                    item { Text(list?.let { "${it.first} standings" } ?: "Getting standings", Modifier.padding(start = Edge, bottom = 8.dp)) }
                    items(list?.second.orEmpty()) { s ->
                        Line({ s.team?.let(model::openTeam) }) {
                            Num(s.position, 22.dp)
                            s.team?.let { Disc(it.id, 38.dp) }
                            Cond(if (view == 0) surname(s) else s.name, 34, Modifier.weight(1f))
                            Cond(s.points, 38)
                        }
                    }
                } else {
                    val r = race?.getOrNull()
                    item { Text(r?.race ?: "Getting the result", Modifier.padding(start = Edge, bottom = 8.dp)) }
                    items(r?.rows.orEmpty()) { f ->
                        Line({ model.openTeam(f.team) }) {
                            Num(f.position, 22.dp)
                            Disc(f.team.id, 38.dp)
                            Cond(f.name.substringAfterLast(" "), 34, Modifier.weight(1f))
                            Text(f.time, fontSize = 16.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LeagueMatchesScreen(model: CrestModel, league: League, current: Int) = Page(Sport.Football.color) {
    var day by rememberSaveable { mutableIntStateOf(current) }
    val matches by load(day, model.now) { model.football.matchday(league, day) }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = bottomSpace()) {
        item {
            TopBar(model::back) {
                if (day > 1) TextAction("Earlier") { day-- }
                TextAction("Later") { day++ }
            }
        }
        item { Big(league.label, 64, Modifier.padding(horizontal = Edge), 2) }
        item { Text("Matchday $day", Modifier.padding(horizontal = Edge, vertical = 12.dp), fontSize = 19.sp) }
        val list = matches?.getOrNull()
        if (list.isNullOrEmpty()) item { Note(when { matches == null -> "Getting matches."; matches?.isFailure == true -> matches?.exceptionOrNull()?.message ?: "Matches did not load."; else -> "No matches in this matchday." }) }
        items(list.orEmpty(), { it.id }) { EventRow(it, model) }
        item { Spacer(Modifier.height(8.dp)) }
    }
}
