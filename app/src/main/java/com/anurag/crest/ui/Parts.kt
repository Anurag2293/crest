package com.anurag.crest.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anurag.crest.Event
import com.anurag.crest.Liveries
import com.anurag.crest.NEEDS_KEY
import com.anurag.crest.Pattern
import com.anurag.crest.Phase
import com.anurag.crest.Sport
import com.anurag.crest.data.KEY_REJECTED
import java.time.Instant
import kotlin.math.cos
import kotlin.math.sin

/** A team's shield, drawn on a 40 by 46 grid from its colors. */
@Composable
fun Shield(id: String, width: Dp, modifier: Modifier = Modifier) {
    val livery = Liveries.of(id)
    Canvas(modifier.size(width, width * 1.15f)) {
        scale(size.width / 40f, size.height / 46f, Offset.Zero) {
            val outline = Path().apply {
                moveTo(2f, 2f); lineTo(38f, 2f); lineTo(38f, 23f)
                cubicTo(38f, 34f, 30f, 40f, 20f, 44f); cubicTo(10f, 40f, 2f, 34f, 2f, 23f); close()
            }
            val charge = Color(livery.charge)
            fun poly(vararg p: Float) = drawPath(Path().apply {
                moveTo(p[0], p[1]); for (i in 2 until p.size step 2) lineTo(p[i], p[i + 1]); close()
            }, charge)
            clipPath(outline) {
                drawRect(Color(livery.field), size = Size(40f, 46f))
                when (livery.pattern) {
                    Pattern.Pale -> poly(20f, 0f, 40f, 0f, 40f, 46f, 20f, 46f)
                    Pattern.Fess -> poly(0f, 15f, 40f, 15f, 40f, 27f, 0f, 27f)
                    Pattern.Sash -> poly(0f, 0f, 13f, 0f, 40f, 32f, 40f, 46f, 33f, 46f, 0f, 10f)
                    Pattern.Chevron -> poly(0f, 32f, 20f, 14f, 40f, 32f, 40f, 43f, 20f, 25f, 0f, 43f)
                    Pattern.Stripes -> for (x in listOf(5f, 17f, 29f)) poly(x, 0f, x + 6, 0f, x + 6, 46f, x, 46f)
                    Pattern.Quarters -> { poly(20f, 0f, 40f, 0f, 40f, 21f, 20f, 21f); poly(0f, 21f, 20f, 21f, 20f, 46f, 0f, 46f) }
                }
            }
            drawPath(outline, Color(0x80FFFFFF), style = Stroke(1.6f, join = StrokeJoin.Round))
        }
    }
}

@Composable
fun Shields(e: Event, width: Dp) = when {
    e.home != null && e.away != null -> Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        Shield(e.home.id, width); Shield(e.away.id, width)
    }
    else -> Shield(if (e.sport == Sport.F1) "f1" else e.id, width)
}

@Composable
fun Star(on: Boolean, name: String, tint: Color, toggle: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).clickable(role = Role.Checkbox, onClick = toggle)
            .semantics { contentDescription = if (on) "Unfollow $name" else "Follow $name" },
        contentAlignment = Alignment.Center,
    ) { StarShape(on, tint, 20.dp) }
}

@Composable
fun StarShape(filled: Boolean, tint: Color, size: Dp) = Canvas(Modifier.size(size)) {
    val c = center
    val path = Path().apply {
        for (i in 0 until 10) {
            val r = this@Canvas.size.minDimension / 2 * if (i % 2 == 0) 1f else 0.45f
            val a = Math.toRadians(-90.0 + 36 * i)
            val p = Offset(c.x + (r * cos(a)).toFloat(), c.y + 1f + (r * sin(a)).toFloat())
            if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
        }
        close()
    }
    if (filled) drawPath(path, tint) else drawPath(path, tint, style = Stroke(1.6.dp.toPx(), join = StrokeJoin.Round))
}

@Composable
fun Header(title: String, sub: String? = null, color: Color = LocalPalette.current.ink, back: (() -> Unit)? = null) {
    Column(Modifier.fillMaxWidth().statusBarsPadding().padding(start = 22.dp, end = 22.dp, top = 12.dp, bottom = 14.dp)) {
        if (back != null) Text(
            "Back", Modifier.clip(RoundedCornerShape(8.dp)).clickable(role = Role.Button, onClick = back).padding(vertical = 12.dp).padding(end = 16.dp),
            color = LocalPalette.current.dim, fontWeight = FontWeight.SemiBold, fontSize = 15.sp,
        )
        Text(title, color = color, fontSize = 33.sp, lineHeight = 36.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.9).sp)
        if (sub != null) Text(sub, Modifier.padding(top = 4.dp), color = if (color == LocalPalette.current.ink) LocalPalette.current.dim else color.copy(alpha = .8f), fontSize = 15.sp)
    }
}

@Composable
fun Section(title: String, trailing: @Composable () -> Unit = {}) = Row(
    Modifier.fillMaxWidth().padding(start = 22.dp, end = 22.dp, top = 22.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom,
) {
    Text(title, Modifier.weight(1f), color = LocalPalette.current.ink, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    trailing()
}

/** A ruled line in a list on the plain surface. */
@Composable
fun Line(onClick: (() -> Unit)? = null, end: Dp = 22.dp, content: @Composable RowScope.() -> Unit) {
    val p = LocalPalette.current
    Column(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)) {
        Spacer(Modifier.padding(horizontal = 22.dp).fillMaxWidth().height(1.dp).background(p.line))
        Row(
            Modifier.fillMaxWidth().heightIn(min = 46.dp).padding(start = 22.dp, end = end, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) { content() }
    }
}

@Composable
fun Num(text: String, width: Dp = 40.dp, bold: Boolean = false, small: Boolean = false) = Text(
    text, Modifier.width(width), style = androidx.compose.material3.LocalTextStyle.current.merge(Figures), textAlign = TextAlign.End,
    color = if (bold) LocalPalette.current.ink else LocalPalette.current.dim, fontSize = if (small) 13.sp else 15.sp,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal, maxLines = 1, softWrap = false,
)

@Composable
fun Chips(labels: List<String>, selected: Int, modifier: Modifier = Modifier, pick: (Int) -> Unit) {
    val p = LocalPalette.current
    LazyRow(
        modifier.fillMaxWidth(), rememberLazyListState((selected - 1).coerceAtLeast(0)),
        contentPadding = PaddingValues(horizontal = 18.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        itemsIndexed(labels) { i, label ->
            Box(
                Modifier.heightIn(min = 48.dp).clickable(role = Role.Tab, onClick = { pick(i) }), contentAlignment = Alignment.Center,
            ) {
                Text(
                    label, Modifier.clip(CircleShape).background(if (i == selected) p.ink else p.raised).padding(horizontal = 14.dp, vertical = 8.dp),
                    color = if (i == selected) p.surface else p.ink, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun Note(text: String, action: String? = null, onClick: () -> Unit = {}) {
    val p = LocalPalette.current
    Row(
        Modifier.padding(horizontal = 22.dp, vertical = 8.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(p.raised)
            .then(if (action != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(text, Modifier.weight(1f), color = p.ink, fontSize = 15.sp)
        if (action != null) Text(action, color = p.first, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    }
}

/** What to say when a sport has nothing to show, or null when nothing is wrong. */
@Composable
fun SportNotice(sport: Sport, error: String?, openSettings: () -> Unit) = when (error) {
    null -> Unit
    NEEDS_KEY -> Note(
        if (sport == Sport.Football) "Football needs a free key from football-data.org." else "Live cricket needs a free key from CricketData.",
        "Add key", openSettings,
    )
    KEY_REJECTED -> Note("Your ${sport.label.lowercase()} key was not accepted.", "Check key", openSettings)
    else -> Note("${sport.label} did not refresh. $error")
}

/** One moment on the timeline, painted with the sky at its hour and blended into its neighbors. */
@Composable
fun SkyRow(above: Color, sky: Color, below: Color, minHeight: Dp = 74.dp, onClick: (() -> Unit)? = null, content: @Composable RowScope.(Color) -> Unit) {
    Row(
        Modifier.fillMaxWidth()
            .background(Brush.verticalGradient(0f to lerp(above, sky, .5f), .3f to sky, .7f to sky, 1f to lerp(sky, below, .5f)))
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .heightIn(min = minHeight).padding(horizontal = 20.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) { content(Sky.ink(sky)) }
}

@Composable
fun TimeCell(top: String?, time: String, ink: Color) = Column(Modifier.width(70.dp), horizontalAlignment = Alignment.End) {
    if (top != null) Text(top, color = ink, fontSize = 13.sp, lineHeight = 16.sp, fontWeight = FontWeight.SemiBold)
    Text(time, color = ink, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
}

@Composable
fun EventText(e: Event, ink: Color, modifier: Modifier = Modifier, strong: Boolean = true, more: Int = 0) = Column(modifier) {
    Text(
        e.heading, color = ink, fontSize = if (strong) 17.sp else 16.sp, lineHeight = 21.sp,
        fontWeight = if (strong) FontWeight.Bold else FontWeight.Medium, letterSpacing = (-0.2).sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
    )
    val detail = if (more > 0) "${e.league}, and $more more" else e.detail
    if (detail.isNotEmpty()) Text(detail, Modifier.padding(top = 1.dp), color = ink.copy(alpha = .86f), fontSize = 13.5.sp, lineHeight = 18.sp, maxLines = 4, overflow = TextOverflow.Ellipsis)
}

data class Moment(val at: Instant, val event: Event? = null, val title: String = "", val detail: String = "", val showDate: Boolean = false)

/** A block of sky rows for screens outside the home timeline. */
@Composable
fun SkyBlock(moments: List<Moment>, followed: (Event) -> Boolean = { false }, open: ((Event) -> Unit)? = null) = Column {
    val skies = moments.map { Sky.at(it.at) }
    moments.forEachIndexed { i, m ->
        SkyRow(
            skies.getOrElse(i - 1) { skies[i] }, skies[i], skies.getOrElse(i + 1) { skies[i] }, 62.dp,
            if (open != null && m.event != null) { { open(m.event) } } else null,
        ) { ink ->
            TimeCell(m.at.day().shortWeekday(), if (m.event?.phase == Phase.Live) "Live" else m.at.clock(), ink)
            if (m.event != null) {
                if (m.event.home != null) Shields(m.event, 22.dp)
                EventText(m.event, ink, Modifier.weight(1f), followed(m.event))
                if (followed(m.event)) StarShape(true, if (ink == Color.White) Lamp else ink, 14.dp)
            } else Column(Modifier.weight(1f)) {
                Text(m.title, color = ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(m.detail, color = ink.copy(alpha = .86f), fontSize = 13.5.sp)
            }
        }
    }
}
