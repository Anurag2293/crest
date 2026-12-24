package com.anurag.crest.ui

import android.graphics.Paint
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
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
import com.anurag.crest.data.Chess
import com.anurag.crest.data.Side
import com.anurag.crest.inline
import com.anurag.crest.moment
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** One board fills the screen. Swipe up for the next, or open the list to pick a board or a round. */
@Composable
fun ChessRoundScreen(model: CrestModel, route: Route.ChessRound) = Page(Sport.Chess.color) {
    val rounds by load(route.tourId) { model.chess.rounds(route.tourId) }
    var roundId by rememberSaveable { mutableStateOf(route.roundId) }
    val round = rounds?.getOrNull()?.firstOrNull { it.id == roundId }
    val live = round?.phase == Phase.Live || (round == null && route.live)
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(live, roundId) { while (live) { delay(30_000); tick++ } }
    // A new round clears the board; a tick keeps the old position until the new one arrives.
    val games by key(roundId) { load(tick, live) { model.chess.games(route.tourId, roundId, live) } }
    val list = games?.getOrNull().orEmpty()
    val pager = key(roundId) { rememberPagerState { list.size } }
    var listed by rememberSaveable { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    BackHandler(listed) { listed = false }

    val team = Team("chess:${route.tourId}", route.name)
    val state = round?.let {
        when (it.phase) {
            Phase.Live -> "${it.name}, live"
            Phase.Done -> "${it.name}, finished"
            Phase.Upcoming -> it.start?.let { s -> "${it.name}, ${s.moment(model.now).inline()}" } ?: it.name
        }
    }.orEmpty()
    Column(Modifier.fillMaxSize().navigationBarsPadding()) {
        TopBar({ if (listed) listed = false else model.back() }) {
            TextAction(if (listed) "Board" else "All boards") { listed = !listed }
            FollowAction(model, team)
        }
        val (short, section) = Chess.nameParts(route.name)
        Text(listOf(short, section).filter { it.isNotEmpty() }.joinToString(", "), Modifier.padding(horizontal = Edge), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(state, Modifier.padding(horizontal = Edge))
        if (listed) {
            rounds?.getOrNull()?.takeIf { it.size > 1 }?.let { all ->
                Chips(all.map { it.name }, all.indexOfFirst { it.id == roundId }, Modifier.padding(vertical = 8.dp)) { roundId = all[it].id }
            }
            LazyColumn(Modifier.fillMaxSize()) {
                itemsIndexed(list, { _, g -> g.id }) { i, g ->
                    Line({ scope.launch { pager.scrollToPage(i) }; listed = false }) {
                        Cond(Chess.surname(g.white.name), 26, Modifier.weight(1f))
                        if (g.whiteScore.isEmpty()) Text("Playing", fontSize = 15.sp) else Cond("${g.whiteScore}–${g.blackScore}", 26)
                        Cond(Chess.surname(g.black.name), 26, Modifier.weight(1f), TextAlign.End)
                    }
                }
            }
        } else if (list.isEmpty()) {
            val opens = round?.start?.takeIf { games?.isSuccess == true && round.phase == Phase.Upcoming }
            if (LocalLooks.current.url(team.id) != null) Logo(team.id, Modifier.padding(horizontal = Edge, vertical = 24.dp).fillMaxWidth().aspectRatio(2f).clip(RoundedCornerShape(20.dp)))
            if (opens != null) Big(opens.moment(model.now), 60, Modifier.padding(horizontal = Edge).padding(bottom = 10.dp), 2)
            if (opens != null) Text("Boards appear here once the pairings are out.", Modifier.padding(horizontal = Edge))
            else Note(when { games == null -> "Getting the boards."; games!!.isFailure -> games!!.exceptionOrNull()?.message ?: "Something went wrong."; else -> "Pairings are not out yet." })
        } else VerticalPager(pager, Modifier.fillMaxSize(), key = { list.getOrNull(it)?.id ?: it }) { i ->
            val g = list[i]
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val side = minOf(maxWidth, maxHeight - 250.dp)
                Column {
                    PlayerRow(g.black, g.blackScore, g.whiteScore == "1")
                    Board(g.fen, g.lastMove, "${Chess.displayName(g.white.name)} against ${Chess.displayName(g.black.name)}", Modifier.width(side).align(Alignment.CenterHorizontally))
                    PlayerRow(g.white, g.whiteScore, g.blackScore == "1")
                    Rule(Modifier.padding(horizontal = Edge))
                    Text("Board ${i + 1} of ${list.size}" + if (i < list.lastIndex) ". Swipe up for the next." else "", Modifier.padding(horizontal = Edge, vertical = 14.dp))
                }
            }
        }
    }
}

@Composable
private fun PlayerRow(s: Side, score: String, lost: Boolean) = Row(
    Modifier.fillMaxWidth().padding(horizontal = Edge, vertical = 14.dp).alpha(if (lost) .7f else 1f), Arrangement.spacedBy(12.dp), Alignment.CenterVertically,
) {
    Column(Modifier.weight(1f)) {
        BigFit(Chess.surname(s.name), 52, 1)
        val about = listOfNotNull(s.title, s.rating?.toString()).joinToString(" ")
        if (about.isNotEmpty()) Text(about, fontSize = 15.sp)
    }
    Cond(score, 54)
}

private val lightSquare = Color(0xFFF7EBCF)
private val darkSquare = Color(0xFFB07A48)

@Composable
fun Board(fen: String, lastMove: String?, players: String, modifier: Modifier) {
    val context = LocalContext.current
    val paint = remember { Paint().apply { typeface = context.resources.getFont(R.font.chess_pieces); textAlign = Paint.Align.CENTER } }
    Canvas(modifier.aspectRatio(1f).semantics { contentDescription = "Chess board, $players" }) {
        val cell = size.width / 8
        val marked = lastMove?.takeIf { it.length >= 4 }?.let { setOf(it.substring(0, 2), it.substring(2, 4)) }.orEmpty()
        for (y in 0..7) for (x in 0..7) {
            val color = when { "${'a' + x}${8 - y}" in marked -> Color(0xFFE9C44A); (x + y) % 2 == 0 -> lightSquare; else -> darkSquare }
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
                    if (c.isUpperCase()) { drawPath(shape, Ink, style = Stroke(cell * .075f)); drawPath(shape, Color.White) } else drawPath(shape, Color(0xFF14182B))
                }
                x++
            }
        }
    }
}
