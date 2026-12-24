package com.anurag.crest.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anurag.crest.Blocks
import com.anurag.crest.CrestModel
import com.anurag.crest.Event
import com.anurag.crest.Phase
import com.anurag.crest.Route
import com.anurag.crest.Sport
import com.anurag.crest.Team
import com.anurag.crest.clock
import com.anurag.crest.data.League
import com.anurag.crest.data.Standing
import com.anurag.crest.data.TableRow
import com.anurag.crest.data.Weekend
import com.anurag.crest.data.cricketTeam
import com.anurag.crest.day
import com.anurag.crest.inline
import com.anurag.crest.moment
import com.anurag.crest.relative

@Composable
fun TeamScreen(model: CrestModel, team: Team) = Page(Color(LocalLooks.current.color(team.id))) {
    LaunchedEffect(team.id) { model.prepare(team.id) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
        TopBar(model::back) { FollowAction(model, team) }
        when (sportOf(team.id)) {
            Sport.F1 -> Constructor(model, team)
            Sport.Football -> Club(model, team)
            else -> Side(model, team)
        }
    }
}

@Composable
private fun Title(team: Team, under: String?) = Row(Modifier.padding(start = Edge, end = Edge, top = 4.dp, bottom = 26.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) {
        BigFit(team.name, 84, 2)
        if (under != null) Text(under, Modifier.padding(top = 10.dp), fontSize = 19.sp, lineHeight = 24.sp)
    }
    if (LocalLooks.current.url(team.id) != null) Disc(team.id, 116.dp)
}

@Composable
private fun Fact(small: String, large: String, onClick: () -> Unit) = Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = Edge)) {
    Rule()
    Text(small, Modifier.padding(top = 16.dp))
    Big(large, 43, Modifier.padding(top = 8.dp, bottom = 24.dp), 2)
}

/** What is on now, the next match and the last one. */
@Composable
private fun Matches(model: CrestModel, team: Team, events: List<Event>) {
    val live = events.firstOrNull { it.phase == Phase.Live }
    val next = Blocks.next(events, model.now)
    val last = Blocks.last(events)
    if (live != null) Fact("Live now", if (live.sport == Sport.Football || live.status.isEmpty()) live.heading else live.status) { model.openEvent(live) }
    if (next != null) {
        val at = next.start.moment(model.now).inline()
        Fact("Next, $at" + if (at.startsWith("in ")) ", ${next.start.day()}" else "", opponent(team, next)) { model.openEvent(next) }
    }
    if (last != null) Fact("Last match, ${last.start.day().relative().inline()}", outcome(team, last)) { model.openEvent(last) }
    if (live == null && next == null && last == null) Text(if (model.firstLoad) "Getting matches." else "No matches in the feed right now.", Modifier.padding(horizontal = Edge, vertical = 12.dp))
}

private fun opponent(team: Team, e: Event): String {
    val other = e.other(team.id)?.name ?: "To be decided"
    return if (e.sport == Sport.Football) "$other ${if (e.home?.id == team.id) "at home" else "away"}" else "vs $other"
}

private fun outcome(team: Team, e: Event) = if (e.sport == Sport.Football)
    "${Blocks.result(team.id, e)} ${e.scoreOf(team.id).orEmpty()}–${e.other(team.id)?.let { e.scoreOf(it.id) }.orEmpty()}" else e.status.ifEmpty { e.heading }

@Composable
private fun Club(model: CrestModel, team: Team) {
    val events = model.eventsFor(team.id)
    val leagues = events.map { it.league }.toSet()
    val league = League.entries.filter { it.matches in leagues }.let { l -> l.firstOrNull { it != League.ChampionsLeague } ?: l.firstOrNull() }
    val table by load(league, model.now) { league?.let { model.football.table(it) } }
    val rows = table?.getOrNull()?.groups?.map { it.second }?.firstOrNull { g -> g.any { it.team.id == team.id } }.orEmpty()
    val mine = rows.firstOrNull { it.team.id == team.id }
    Title(team, if (mine != null && league != null) "${ordinal(mine.position)} in the ${league.label}" else league?.label)
    Matches(model, team, events)
    if (mine != null && league != null) {
        val from = (rows.indexOf(mine) - 2).coerceIn(0, (rows.size - 5).coerceAtLeast(0))
        Bars(rows.subList(from, (from + 5).coerceAtMost(rows.size)), rows.first().points, team.id, model)
        Line({ model.open(Route.SportPage(Sport.Football)) }, rule = false) { Cond("Football", 30) }
    }
}

@Composable
fun Bars(rows: List<TableRow>, most: Int, mine: String?, model: CrestModel) = rows.forEach {
    BarRow(it.team, it.team.name, "${it.points}", it.points / most.coerceAtLeast(1).toFloat(), it.team.id == mine) { if (it.team.id != mine) model.openTeam(it.team) }
}

fun ordinal(n: Int) = "$n" + when { n % 100 in 11..13 -> "th"; n % 10 == 1 -> "st"; n % 10 == 2 -> "nd"; n % 10 == 3 -> "rd"; else -> "th" }

@Composable
private fun Side(model: CrestModel, team: Team) {
    val events = model.eventsFor(team.id)
    Title(team, null)
    Matches(model, team, events)
    val next = Blocks.next(events, model.now)
    val later = events.filter { it.phase == Phase.Upcoming && it.start > model.now && it.id != next?.id }.take(4)
    if (later.isNotEmpty()) { Section("After that"); later.forEach { EventRow(it, model) } }
    val cards = model.cards.filter { c -> c.teams.any { cricketTeam(it + if (c.women) " women" else "").id == team.id } }
    if (cards.isNotEmpty()) { Section("Scorecards"); cards.take(6).forEach { CardRow(it, model) } }
}

@Composable
private fun Constructor(model: CrestModel, team: Team) {
    val drivers by load(model.now) { model.f1.drivers() }
    val teams by load(model.now) { model.f1.constructors() }
    val season = teams?.getOrNull()?.first
    val mine = teams?.getOrNull()?.second?.firstOrNull { it.team?.id == team.id }
    Title(team, mine?.let { "${it.position.toIntOrNull()?.let(::ordinal) ?: it.position} in $season, ${it.points} points" })
    NextWeekend(model)
    Spacer(Modifier.height(28.dp))
    drivers?.getOrNull()?.second.orEmpty().filter { it.team?.id == team.id }.forEach { d ->
        Line(height = 76.dp) {
            Cond(surname(d), 48, Modifier.weight(1f))
            Text(d.position.toIntOrNull()?.let(::ordinal) ?: d.position)
            Cond(d.points, 50, align = TextAlign.End)
        }
    }
    Line({ model.open(Route.SportPage(Sport.F1)) }) { Cond("Formula 1", 30) }
}

fun surname(s: Standing) = s.name.substringAfter(" ").let { if (s.name.count { c -> c == ' ' } > 1) s.name.substringAfterLast(" ") else it }

/** A countdown between races, and the session times once the weekend is within a week. */
@Composable
fun NextWeekend(model: CrestModel) {
    val w: Weekend = model.weekends.firstOrNull { it.sessions.last().end > model.now } ?: return
    val first = w.sessions.first().start
    val away = first.day().relative(model.now.day())
    if (away.startsWith("In ")) {
        val race = w.sessions.last().start
        Big(away.removePrefix("In "), 122, Modifier.padding(horizontal = Edge))
        Text("until ${w.name}. Race on ${race.day().dayOfWeek.name.lowercase().replaceFirstChar { it.uppercase() }} ${race.clock()}, ${race.day()}.", Modifier.padding(horizontal = Edge).padding(top = 14.dp), fontSize = 19.sp, lineHeight = 25.sp)
        return
    }
    Big(w.name, 84, Modifier.padding(horizontal = Edge).padding(bottom = 14.dp), 2)
    w.sessions.forEach { s ->
        Line(height = 60.dp) {
            Cond(s.name, 32, Modifier.weight(1f))
            Text(when { model.now > s.end -> "Finished"; model.now >= s.start -> "Live"; else -> s.start.moment(model.now) }, textAlign = TextAlign.End)
        }
    }
}
