package com.anurag.crest.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anurag.crest.CrestModel
import com.anurag.crest.data.Innings
import com.anurag.crest.data.Scorecard
import com.anurag.crest.data.cricketTeam
import com.anurag.crest.data.overs

@Composable
fun FullCardScreen(model: CrestModel, card: Scorecard) = Page(Color.White) {
    var shown by rememberSaveable { mutableIntStateOf(card.innings.lastIndex.coerceAtLeast(0)) }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom = 24.dp)) {
        TopBar(model::back)
        Big(card.result, 52, Modifier.padding(horizontal = Edge), 3)
        Text("${card.competition}, ${card.date}\n${card.venue}", Modifier.padding(horizontal = Edge, vertical = 12.dp), color = faint(.75f), fontSize = 16.sp)
        card.innings.forEachIndexed { i, inn ->
            Row(Modifier.fillMaxWidth().padding(horizontal = Edge, vertical = 3.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Disc(cricketTeam(inn.team).id, 34.dp)
                Text(inn.team, Modifier.weight(1f), fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text(inn.score, fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("${inn.overs} ov", color = faint(.75f), fontSize = 14.sp)
                Spacer(Modifier.size(14.dp, 4.dp).background(colors[i % 4]))
            }
        }
        if (card.innings.isEmpty()) { Note("No play was possible."); return@Column }
        Worm(card.innings, Modifier.padding(start = Edge, end = Edge, top = 16.dp).fillMaxWidth().height(210.dp))
        Text("Runs by over. Dots mark wickets.", Modifier.padding(horizontal = Edge, vertical = 6.dp), color = faint(.75f), fontSize = 13.sp)
        Chips(card.innings.mapIndexed { i, n -> if (card.innings.size > 2) "${n.team}, ${if (card.innings.take(i).any { it.team == n.team }) "2nd" else "1st"}" else n.team }, shown, Modifier.padding(top = 6.dp)) { shown = it }
        val inn = card.innings[shown.coerceIn(card.innings.indices)]
        Section("Batting") { Num("Runs", 44.dp, small = true); Num("Balls", 44.dp, small = true); Num("4s", 32.dp, small = true); Num("6s", 32.dp, small = true) }
        inn.batting.forEach { b ->
            Line(height = 48.dp) {
                Column(Modifier.weight(1f)) {
                    Text(b.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                    Text(b.out ?: "not out", color = faint(.75f), fontSize = 13.sp, lineHeight = 17.sp)
                }
                Row { Num("${b.runs}" + if (b.out == null) "*" else "", 44.dp, true); Num("${b.balls}", 44.dp); Num("${b.fours}", 32.dp); Num("${b.sixes}", 32.dp) }
            }
        }
        Section("Bowling") { Num("Overs", 48.dp, small = true); Num("Runs", 44.dp, small = true); Num("Wkts", 44.dp, small = true) }
        inn.bowling.sortedWith(compareBy({ -it.wickets }, { it.runs })).forEach { b ->
            Line(height = 48.dp) {
                Text(b.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Row { Num(overs(b.balls), 48.dp); Num("${b.runs}", 44.dp); Num("${b.wickets}", 44.dp, true) }
            }
        }
    }
}

private val colors = listOf(Color(0xFFB8640F), Color(0xFF2B55E0), Color(0xFF1F7F63), Color(0xFF9A3C8E))

/** Each innings as a line of runs against overs, so two chases can be compared at a glance. */
@Composable
private fun Worm(innings: List<Innings>, modifier: Modifier) {
    val dim = faint(.7f)
    val grid = faint(.14f)
    val measure = rememberTextMeasurer()
    val style = LocalTextStyle.current.copy(color = dim, fontSize = 12.sp, fontFeatureSettings = "tnum")
    val overs = innings.maxOf { it.byOver.size }.coerceAtLeast(1)
    val top = innings.maxOf { it.runs }.coerceAtLeast(1)
    val runStep = listOf(20, 50, 100, 200).first { top / it <= 4 || it == 200 }
    val overStep = listOf(2, 5, 10, 20, 40).first { overs / it <= 5 || it == 40 }
    val spoken = innings.joinToString(". ") { "${it.team} ${it.score} in ${it.overs} overs" }
    Canvas(modifier.semantics { contentDescription = "Runs by over. $spoken" }) {
        val left = 32.dp.toPx(); val foot = 20.dp.toPx(); val pad = 7.dp.toPx()
        fun x(over: Int) = left + (size.width - left - pad) * over / overs
        fun y(runs: Int) = size.height - foot - (size.height - foot - pad) * runs / top
        for (r in runStep..top step runStep) {
            drawLine(grid, Offset(left, y(r)), Offset(size.width, y(r)), 1.dp.toPx())
            val t = measure.measure("$r", style)
            drawText(t, topLeft = Offset(0f, y(r) - t.size.height / 2f))
        }
        for (o in overStep..overs step overStep) {
            val t = measure.measure("$o", style)
            drawText(t, topLeft = Offset((x(o) - t.size.width / 2f).coerceAtMost(size.width - t.size.width), size.height - t.size.height))
        }
        innings.forEachIndexed { i, inn ->
            val color = colors[i % 4]
            val path = Path().apply { moveTo(x(0), y(0)); inn.byOver.forEachIndexed { o, (r, _) -> lineTo(x(o + 1), y(r)) } }
            drawPath(path, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            var down = 0
            inn.byOver.forEachIndexed { o, (r, w) -> if (w > down) drawCircle(color, 4.dp.toPx(), Offset(x(o + 1), y(r))); down = w }
        }
    }
}
