package com.anurag.crest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anurag.crest.CrestModel
import com.anurag.crest.Phase
import com.anurag.crest.Route
import com.anurag.crest.Row as Entry
import com.anurag.crest.Sport
import com.anurag.crest.Timeline
import java.time.ZoneId

val TabBarSpace = PaddingValues(bottom = 120.dp)

@Composable
fun TabBar(current: Sport?, modifier: Modifier, pick: (Sport?) -> Unit) {
    val p = LocalPalette.current
    Row(
        modifier.navigationBarsPadding().padding(horizontal = 14.dp, vertical = 8.dp).fillMaxWidth()
            .shadow(10.dp, CircleShape).background(p.raised, CircleShape).padding(5.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        listOf(null to "All", Sport.Cricket to "Cricket", Sport.Football to "Football", Sport.Chess to "Chess", Sport.F1 to "F1").forEach { (s, label) ->
            Box(
                Modifier.heightIn(min = 48.dp).clip(CircleShape).background(if (s == current) p.ink else Color.Transparent)
                    .clickable(role = Role.Tab) { pick(s) }.semantics { selected = s == current }.padding(horizontal = 15.dp),
                contentAlignment = Alignment.Center,
            ) { Text(label, color = if (s == current) p.surface else p.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1) }
        }
    }
}

@Composable
fun HomeTab(model: CrestModel) {
    val zone = ZoneId.systemDefault()
    val now = model.now
    var only by rememberSaveable { mutableStateOf<String?>(null) }
    val follows = model.prefs.follows
    if (only != null && follows.none { it.id == only }) only = null
    val events = model.events.values.flatten()
    val rows = remember(events, follows, only, now) { Timeline.build(events, follows.map { it.id }.toSet(), only, now, zone) }

    val sky = Sky.at(now)
    val ink = Sky.ink(sky)
    val hour = now.atZone(zone).hour
    val list = rememberLazyListState()
    // Stay on "now", with finished events one scroll up, until the reader scrolls away.
    var moved by rememberSaveable { mutableStateOf(false) }
    val dragged by list.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(dragged) { if (dragged) moved = true }
    LaunchedEffect(rows) { if (!moved) list.scrollToItem(rows.indexOf(Entry.Now)) }

    Column(Modifier.fillMaxSize().background(LocalPalette.current.surface)) {
        Column(Modifier.fillMaxWidth().background(sky)) {
        Box {
            Header(if (hour >= 18 || hour < 5) "Tonight" else "Today", "Times in ${zone.id.substringAfterLast('/').replace('_', ' ')}", ink)
            IconButton({ model.open(Route.Settings) }, Modifier.align(Alignment.BottomEnd).padding(end = 12.dp, bottom = 14.dp)) {
                Icon(Icons.Default.Settings, "Settings", tint = ink)
            }
        }
        key(model.colorsVersion) {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = if (follows.isEmpty()) 20.dp else 8.dp).padding(bottom = 10.dp)) {
                follows.forEach { t ->
                    Column(
                        Modifier.width(72.dp).clip(RoundedCornerShape(12.dp)).clickable { only = if (only == t.id) null else t.id }
                            .semantics { selected = only == t.id }.padding(vertical = 6.dp).alpha(if (only == null || only == t.id) 1f else .45f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Shield(t.id, 38.dp)
                        Text(t.name, Modifier.padding(top = 5.dp, start = 3.dp, end = 3.dp), color = ink, fontSize = 12.5.sp, lineHeight = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Column(
                    Modifier.width(if (follows.isEmpty()) 220.dp else 72.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button) { model.open(Route.Follow) }.padding(vertical = 6.dp),
                    horizontalAlignment = if (follows.isEmpty()) Alignment.Start else Alignment.CenterHorizontally,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(38.dp, 43.7.dp).padding(2.dp).background(ink.copy(alpha = .16f), RoundedCornerShape(8.dp)), Alignment.Center) {
                            Icon(Icons.Default.Add, null, tint = ink)
                        }
                        if (follows.isEmpty()) Text("Choose teams to follow", Modifier.padding(start = 12.dp), color = ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                    if (follows.isNotEmpty()) Text("Follow", Modifier.padding(top = 5.dp), color = ink, fontSize = 12.5.sp, lineHeight = 15.sp)
                }
            }
        }
        }
        key(model.colorsVersion) {
            LazyColumn(Modifier.fillMaxSize(), list) {
                val skies = rows.mapIndexed { i, r ->
                    when (r) {
                        is Entry.Item -> if (r.event.phase == Phase.Live) sky else Sky.at(r.event.start)
                        Entry.Now -> sky
                        is Entry.Day -> (rows.getOrNull(i + 1) as? Entry.Item)?.let { Sky.at(it.event.start) } ?: sky
                    }
                }
                itemsIndexed(rows) { i, row ->
                    val mine = skies[i]
                    val above = skies.getOrElse(i - 1) { mine }
                    val below = skies.getOrElse(i + 1) { mine }
                    when (row) {
                        is Entry.Day -> SkyRow(above, mine, below, 52.dp) { c ->
                            Text(row.date.relative(now.atZone(zone).toLocalDate()), Modifier.padding(start = 84.dp), color = c, fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.5).sp)
                        }
                        Entry.Now -> if (rows.getOrNull(i + 1).let { it is Entry.Item && it.event.phase == Phase.Live }) Box(Modifier.size(1.dp)) else NowRow(now.clock(), model.firstLoad)
                        is Entry.Item -> if (row.event.phase == Phase.Live) LiveRow(row, model) else SkyRow(above, mine, below, onClick = { if (row.more > 0) model.tab(row.event.sport) else model.openEvent(row.event) }) { c ->
                            TimeCell(null, row.event.start.clock(), c)
                            Shields(row.event, if (row.followed) 28.dp else 22.dp)
                            EventText(row.event, c, Modifier.weight(1f), row.followed, row.more)
                            if (row.followed) StarShape(true, if (c == Color.White) Lamp else c, 14.dp)
                        }
                    }
                }
                item { Footer(model, only) }
            }
        }
    }
}

@Composable
private fun NowRow(time: String, loading: Boolean) = Row(
    Modifier.fillMaxWidth().background(Lamp).padding(horizontal = 20.dp, vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp),
) {
    Text(time, Modifier.width(70.dp), color = Navy, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End, maxLines = 1, softWrap = false)
    Text(if (loading) "Getting the latest" else "Nothing in play right now", color = Navy, fontSize = 15.sp, fontWeight = FontWeight.Medium)
}

@Composable
private fun LiveRow(row: Entry.Item, model: CrestModel) = Row(
    Modifier.fillMaxWidth().background(Lamp).clickable { model.openEvent(row.event) }.heightIn(min = 84.dp).padding(horizontal = 20.dp, vertical = 12.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
) {
    TimeCell(null, "Now", Navy)
    Shields(row.event, if (row.followed) 28.dp else 22.dp)
    EventText(row.event, Navy, Modifier.weight(1f), row.followed)
    if (row.followed) StarShape(true, Navy, 14.dp)
}

@Composable
private fun Footer(model: CrestModel, only: String?) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().background(p.surface).padding(top = 14.dp).padding(TabBarSpace)) {
        val next = model.weekends.firstOrNull { w -> w.sessions.last().end > model.now }
        if (next != null && (only == null || only.startsWith("f1:")) && next.sessions.first().start > model.now.plusSeconds(6 * 86400)) {
            Section("Further ahead")
            Line({ model.tab(Sport.F1) }) {
                Shield("f1", 26.dp)
                Text("${next.name} Grand Prix", Modifier.weight(1f), color = p.ink, fontWeight = FontWeight.SemiBold)
                Text(next.sessions.first().start.day().relative(), color = p.dim, fontSize = 15.sp)
            }
        }
        Sport.entries.forEach { s -> SportNotice(s, model.errors[s]) { model.open(Route.Settings) } }
    }
}
