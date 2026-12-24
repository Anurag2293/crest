package com.anurag.crest.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anurag.crest.CrestModel
import com.anurag.crest.Phase
import com.anurag.crest.R
import com.anurag.crest.Route
import com.anurag.crest.Sport
import com.anurag.crest.Team
import com.anurag.crest.data.Broadcast
import com.anurag.crest.data.Chess
import com.anurag.crest.data.Side
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ChessTab(model: CrestModel) {
    val p = LocalPalette.current
    val list by load(model.now) { model.chess.broadcasts() }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = TabBarSpace) {
        item { Header("Chess") }
        val all = list?.getOrNull()
        if (all == null) item { if (list == null) Note("Getting tournaments.") else SportNotice(Sport.Chess, list?.exceptionOrNull()?.message ?: "Something went wrong.") {} }
        for ((phase, title) in listOf(Phase.Live to "Being played", Phase.Upcoming to "Next rounds", Phase.Done to "Finished rounds")) {
            val group = all.orEmpty().filter { it.phase == phase }.sortedWith(
                compareBy<Broadcast>({ !model.prefs.isFollowed(it.followId) }, { -it.tier })
                    .thenBy { if (phase == Phase.Upcoming) it.start?.epochSecond ?: Long.MAX_VALUE else -(it.start?.epochSecond ?: 0) }
            )
            if (group.isEmpty()) continue
            item { Section(title) }
            items(group, { it.tourId }) { b ->
                val on = model.prefs.isFollowed(b.followId)
                Line({ model.open(Route.ChessRound(b.tourId, b.name, b.roundId, b.phase == Phase.Live)) }, end = 8.dp) {
                    Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                        Text(b.name, color = p.ink, fontWeight = if (b.tier >= 4 || on) FontWeight.Bold else FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                        val time = b.start?.let { "${it.day().relative()}, ${it.clock()}" }
                        Text(listOfNotNull(b.roundName, time, b.location).joinToString(", "), color = p.dim, fontSize = 13.5.sp, lineHeight = 18.sp)
                    }
                    Star(on, b.name, if (on) p.second else p.dim) { model.prefs.toggle(Team(b.followId, b.name)) }
                }
            }
        }
    }
}

@Composable
fun ChessRoundScreen(model: CrestModel, route: Route.ChessRound) {
    val p = LocalPalette.current
    val rounds by load(route.tourId) { model.chess.rounds(route.tourId) }
    var roundId by rememberSaveable { mutableStateOf(route.roundId) }
    val round = rounds?.getOrNull()?.firstOrNull { it.id == roundId }
    val live = round?.phase == Phase.Live || (round == null && route.live)
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(live, roundId) { while (live) { delay(30_000); tick++ } }
    // A new round clears the board; a tick keeps the old position until the new one arrives.
    val games by androidx.compose.runtime.key(roundId) { load(tick, live) { model.chess.games(route.tourId, roundId, live) } }
    var shown by rememberSaveable(roundId) { mutableStateOf<String?>(null) }
    val list = games?.getOrNull().orEmpty()
    val game = list.firstOrNull { it.id == shown } ?: list.firstOrNull()
    val state = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LazyColumn(Modifier.fillMaxSize().navigationBarsPadding(), state, contentPadding = PaddingValues(bottom = 24.dp)) {
        item {
            Header(route.name, back = model::back, sub = round?.let {
                when (it.phase) {
                    Phase.Live -> "${it.name}, being played"
                    Phase.Done -> "${it.name}, finished"
                    Phase.Upcoming -> it.start?.let { s -> "${it.name}, ${s.day().relative()} ${s.clock()}" } ?: it.name
                }
            })
        }
        rounds?.getOrNull()?.takeIf { it.size > 1 }?.let { all ->
            item { Chips(all.map { it.name }, all.indexOfFirst { it.id == roundId }, Modifier.padding(bottom = 6.dp)) { roundId = all[it].id } }
        }
        if (game != null) item {
            Column(Modifier.padding(horizontal = 22.dp)) {
                PlayerRow(game.black, game.blackScore)
                Board(game.fen, game.lastMove, "${Chess.displayName(game.white.name)} against ${Chess.displayName(game.black.name)}", Modifier.fillMaxWidth())
                PlayerRow(game.white, game.whiteScore)
            }
        }
        else item { Note(when { games == null -> "Getting the boards."; games!!.isFailure -> games!!.exceptionOrNull()?.message ?: "Something went wrong."; else -> "Pairings are not out yet." }) }
        if (list.size > 1) {
            item { Section("All boards") }
            items(list, { it.id }) { g ->
                val bold = if (g.id == game?.id) FontWeight.Bold else FontWeight.Medium
                Line({ shown = g.id; scope.launch { state.animateScrollToItem(0) } }) {
                    Text(Chess.surname(g.white.name), Modifier.weight(1f), color = p.ink, fontSize = 15.sp, fontWeight = bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        if (g.whiteScore.isEmpty()) "playing" else "${g.whiteScore}–${g.blackScore}", Modifier.width(62.dp), textAlign = TextAlign.Center,
                        color = if (g.whiteScore.isEmpty()) p.dim else p.ink, fontSize = if (g.whiteScore.isEmpty()) 13.sp else 15.sp, fontWeight = FontWeight.Bold,
                    )
                    Text(Chess.surname(g.black.name), Modifier.weight(1f), color = p.ink, fontSize = 15.sp, fontWeight = bold, textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun PlayerRow(s: Side, score: String) = Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
    val p = LocalPalette.current
    Row(Modifier.weight(1f)) {
        Text(listOfNotNull(s.title, Chess.displayName(s.name)).joinToString(" "), Modifier.weight(1f, false), color = p.ink, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        if (s.rating != null) Text("${s.rating}", Modifier.padding(horizontal = 8.dp), color = p.dim)
    }
    Text(score, color = p.ink, fontWeight = FontWeight.Bold, fontSize = 18.sp)
}

@Composable
fun Board(fen: String, lastMove: String?, players: String, modifier: Modifier) {
    val p = LocalPalette.current
    val context = LocalContext.current
    val paint = remember { Paint().apply { typeface = context.resources.getFont(R.font.chess_pieces); textAlign = Paint.Align.CENTER } }
    Canvas(modifier.aspectRatio(1f).semantics { contentDescription = "Chess board, $players" }) {
        val cell = size.width / 8
        val marked = lastMove?.takeIf { it.length >= 4 }?.let { setOf(it.substring(0, 2), it.substring(2, 4)) }.orEmpty()
        for (y in 0..7) for (x in 0..7) {
            val color = when { "${'a' + x}${8 - y}" in marked -> Color(0xFFE9C44A); (x + y) % 2 == 0 -> p.boardLight; else -> p.boardDark }
            drawRect(color, Offset(x * cell, y * cell), Size(cell + .5f, cell + .5f))
        }
        paint.textSize = cell * .92f
        val m = paint.fontMetrics
        fen.substringBefore(" ").split("/").forEachIndexed { y, row ->
            var x = 0
            for (c in row) {
                if (c.isDigit()) { x += c.digitToInt(); continue }
                val glyph = when (c.lowercaseChar()) { 'k' -> "\u265A"; 'q' -> "\u265B"; 'r' -> "\u265C"; 'b' -> "\u265D"; 'n' -> "\u265E"; else -> "\u265F" }
                val path = android.graphics.Path()
                paint.getTextPath(glyph, 0, 1, 0f, 0f, path)
                val box = android.graphics.RectF().also { path.computeBounds(it, true) }
                translate((x + .5f) * cell, (y + .5f) * cell - box.centerY()) {
                    val shape = path.asComposePath()
                    if (c.isUpperCase()) { drawPath(shape, Navy, style = Stroke(cell * .075f)); drawPath(shape, Color.White) } else drawPath(shape, Color(0xFF14182B))
                }
                x++
            }
        }
    }
}
