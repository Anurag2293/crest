package com.anurag.crest.ui

import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anurag.crest.CrestModel
import com.anurag.crest.Sport

@Composable
fun F1Tab(model: CrestModel) {
    val p = LocalPalette.current
    var view by rememberSaveable { mutableIntStateOf(0) }
    val drivers by load(model.now) { model.f1.drivers() }
    val teams by load(model.now) { model.f1.constructors() }
    val last by load(model.now) { model.f1.lastRace() }
    val weekend = model.weekends.firstOrNull { it.sessions.last().end > model.now }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = TabBarSpace) {
        if (weekend == null) item { Header("Formula 1") } else {
            val first = weekend.sessions.first().start.day()
            val on = weekend.sessions.first().start < model.now
            item {
                Header(
                    if (on) "${weekend.name}, this weekend" else "${weekend.name} ${first.relative().replaceFirstChar { if (it == 'I' || it == 'T') it.lowercase() else "$it" }}",
                    "Round ${weekend.round}, ${weekend.location}, from $first",
                )
            }
            item { SkyBlock(weekend.sessions.map { s -> Moment(s.start, title = s.name, detail = if (model.now in s.start..s.end) "Under way" else s.start.day().toString()) }) }
        }
        item { SportNotice(Sport.F1, model.errors[Sport.F1]) {} }
        item { Chips(listOf("Drivers", "Constructors", "Last race"), view, Modifier.padding(top = 14.dp)) { view = it } }
        if (view < 2) {
            val table = if (view == 0) drivers else teams
            val rows = table?.getOrNull()?.second.orEmpty()
            item { Section(table?.getOrNull()?.first?.let { "$it standings" } ?: if (table == null) "Getting standings" else "Standings did not load") }
            items(rows) { r ->
                val on = r.team != null && model.prefs.isFollowed(r.team.id)
                Line(end = if (view == 1) 8.dp else 22.dp) {
                    Num(r.position, 22.dp)
                    if (r.team != null) Shield(r.team.id, 22.dp)
                    Text(r.name, Modifier.weight(1f), color = p.ink, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (view == 0 && r.team != null) Text(r.team.name, color = p.dim, fontSize = 14.sp, maxLines = 1)
                    Num(r.points, 44.dp, true)
                    if (view == 1 && r.team != null) Star(on, r.name, if (on) p.second else p.dim) { model.prefs.toggle(r.team); model.refresh() }
                }
            }
        } else {
            val race = last?.getOrNull()
            item { Section(race?.race ?: if (last == null) "Getting the result" else "The result did not load") }
            items(race?.rows.orEmpty()) { r ->
                Line {
                    Num(r.position, 22.dp)
                    Shield(r.team.id, 22.dp)
                    Text(r.name, Modifier.weight(1f), color = p.ink, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Num(r.time, 104.dp)
                }
            }
        }
    }
}
