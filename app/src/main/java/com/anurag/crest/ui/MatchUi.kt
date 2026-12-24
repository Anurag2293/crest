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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anurag.crest.CrestModel
import com.anurag.crest.Event
import com.anurag.crest.Phase
import com.anurag.crest.Route
import com.anurag.crest.Sport
import com.anurag.crest.Team
import com.anurag.crest.data.Scorecard
import com.anurag.crest.data.cricketTeam
import com.anurag.crest.day
import com.anurag.crest.moment

/** One team in a match: its score or name as large as it fits, with its logo. */
@Composable
private fun TeamLine(team: Team, large: String, small: String?, max: Int, model: CrestModel) = Row(
    Modifier.fillMaxWidth().clickable { model.openTeam(team) }.padding(horizontal = Edge, vertical = 14.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        BigFit(large, max, 2)
        if (small != null) Text(small, Modifier.padding(top = 8.dp), fontSize = 19.sp)
    }
    if (LocalLooks.current.url(team.id) != null) Disc(team.id, 96.dp)
}

/** A football or cricket match that has no scorecard. Yours comes first and gives the page its color. */
@Composable
fun MatchScreen(model: CrestModel, opened: Event) {
    val e = opened.follows.firstNotNullOfOrNull { id -> model.eventsFor(id).firstOrNull { it.id == opened.id } } ?: opened
    val home = e.home ?: Team("", e.title)
    val away = e.away ?: Team("", "To be decided")
    val yours = listOf(home, away).firstOrNull { model.prefs.isFollowed(it.id) }
    Page(Color(LocalLooks.current.color((yours ?: home).id))) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            TopBar(model::back)
            Text(listOf(e.league, e.start.day().toString()).joinToString(", "), Modifier.padding(horizontal = Edge))
            if (e.phase != Phase.Upcoming) Text(if (e.phase == Phase.Live) "Live" else "Finished", Modifier.padding(horizontal = Edge))
            Spacer(Modifier.height(18.dp))
            val order = if (e.sport == Sport.Cricket && yours == away) listOf(away, home) else listOf(home, away)
            order.forEachIndexed { i, t ->
                val score = e.scoreOf(t.id)
                if (score == null) TeamLine(t, t.name, null, 72, model)
                else if (e.sport == Sport.Football) TeamLine(t, score, t.name, 124, model)
                else TeamLine(t, score.substringBefore(" ("), t.name + score.substringAfter(" (", "").removeSuffix(")").let { if (it.isEmpty()) "" else ", $it overs" }, if (i == 0) 108 else 76, model)
            }
            if (e.phase == Phase.Upcoming) Big(e.start.moment(model.now), 56, Modifier.padding(horizontal = Edge, vertical = 22.dp), 2)
            if (e.status.isNotEmpty()) Big(e.status, 44, Modifier.padding(horizontal = Edge, vertical = 22.dp), 3)
            val note = e.detail.takeIf { e.sport == Sport.Football && it != e.league }?.substringAfter("${e.league}, ")?.replaceFirstChar { it.uppercase() }
            if (note != null) Text(note, Modifier.padding(horizontal = Edge))
            if (e.sport == Sport.Cricket && e.phase == Phase.Done) Text("The full scorecard usually arrives within a few days.", Modifier.padding(horizontal = Edge))
        }
    }
}

private fun Scorecard.team(name: String) = cricketTeam(name + if (women) " women" else "")

@Composable
fun CardRow(c: Scorecard, model: CrestModel) = Line({ model.open(Route.Card(c)) }, height = 76.dp) {
    Pair(cricketTeam(c.teams[0]).id, cricketTeam(c.teams[1]).id)
    Column(Modifier.weight(1f)) {
        Cond(c.result, 25, lines = 2)
        Text(listOf(c.teams.joinToString(" vs "), c.kind + if (c.women) " women" else "", c.date.toString()).joinToString(", "), Modifier.padding(top = 3.dp), fontSize = 15.sp, lineHeight = 19.sp)
    }
}

/** A finished cricket match: both scores, the result and the three highest scorers. */
@Composable
fun CardScreen(model: CrestModel, card: Scorecard) {
    val order = card.teams.sortedBy { if (model.prefs.isFollowed(card.team(it).id)) 0 else if (card.result.startsWith(it)) 1 else 2 }
    Page(Color(LocalLooks.current.color(card.team(order.first()).id))) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
            TopBar(model::back)
            Text("${card.competition}, ${card.date}", Modifier.padding(horizontal = Edge))
            Spacer(Modifier.height(10.dp))
            order.forEachIndexed { i, name ->
                val innings = card.innings.filter { it.team == name }
                if (innings.isEmpty()) TeamLine(card.team(name), name, null, 60, model)
                else TeamLine(card.team(name), innings.joinToString(" & ") { it.score }, if (innings.size == 1) "$name, ${innings[0].overs} overs" else name, if (i == 0) 108 else 76, model)
            }
            Big(card.result, 44, Modifier.padding(start = Edge, end = Edge, top = 20.dp, bottom = 22.dp), 3)
            card.innings.flatMap { it.batting }.sortedByDescending { it.runs }.take(3).forEach { b ->
                Line(height = 62.dp) {
                    Cond(b.name.substringAfterLast(" "), 40, Modifier.weight(1f))
                    Text("${b.balls} balls")
                    Cond("${b.runs}" + if (b.out == null) "*" else "", 40, Modifier.width(88.dp), TextAlign.End)
                }
            }
            if (card.innings.isNotEmpty()) Line({ model.open(Route.FullCard(card)) }) { Cond("Full scorecard", 30) }
        }
    }
}
