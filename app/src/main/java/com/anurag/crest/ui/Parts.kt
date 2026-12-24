package com.anurag.crest.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.network.HttpException
import com.anurag.crest.Blocks
import com.anurag.crest.CrestModel
import com.anurag.crest.Event
import com.anurag.crest.NEEDS_KEY
import com.anurag.crest.Phase
import com.anurag.crest.Sport
import com.anurag.crest.Team
import com.anurag.crest.data.Chess
import com.anurag.crest.data.KEY_REJECTED
import com.anurag.crest.moment
import com.anurag.crest.relative
import com.anurag.crest.day
import kotlinx.coroutines.CancellationException

val Edge = 24.dp

/** Loads something for one screen. Null means still loading. */
@Composable
fun <T> load(vararg keys: Any?, block: suspend () -> T): State<Result<T>?> = produceState<Result<T>?>(null, *keys) {
    value = try { Result.success(block()) } catch (e: CancellationException) { throw e } catch (e: Exception) { value?.takeIf { it.isSuccess } ?: Result.failure(e) }
}

/** The team's own logo, or nothing when it has none. */
@Composable
fun Logo(id: String, modifier: Modifier) {
    val looks = LocalLooks.current
    val url = looks.url(id)
    if (url == null) Spacer(modifier)
    else AsyncImage(url, null, modifier, onError = { if (it.result.throwable is HttpException) looks.markDead(url) }, contentScale = ContentScale.Fit)
}

/** A logo on a white disc, so a dark or same-colored one still shows. Tournament artwork keeps its own background. */
@Composable
fun Disc(id: String, size: Dp, modifier: Modifier = Modifier) {
    val looks = LocalLooks.current
    when {
        id.startsWith("chess:") -> if (looks.url(id) != null) Logo(id, modifier.size(size * 1.5f, size * .75f).clip(RoundedCornerShape(size / 9)))
        looks.url(id) == null -> Spacer(modifier.size(size))
        // Formula 1 logos are wide, so a small disc would leave them unreadable.
        id.startsWith("f1:") && size < 50.dp -> Box(modifier.size(size * 1.6f, size).background(Color.White, RoundedCornerShape(size / 4)), Alignment.Center) {
            Logo(id, Modifier.size(size * 1.35f, size * .8f))
        }
        else -> Box(modifier.size(size).background(Color.White, CircleShape), Alignment.Center) { Logo(id, Modifier.size(size * .7f)) }
    }
}

/** Large condensed text that shrinks, then wraps, to fit its width. */
@Composable
fun Big(text: String, max: Int, modifier: Modifier = Modifier, lines: Int = 1, align: TextAlign = TextAlign.Start) {
    val measurer = rememberTextMeasurer()
    BoxWithConstraints(modifier) {
        val width = constraints.maxWidth
        val words = text.split(" ")
        val style = remember(text, max, lines, width) {
            fun at(size: Int) = Condensed.copy(fontSize = size.sp, lineHeight = (size * .95f).sp, textAlign = align)
            fun fits(s: TextStyle, n: Int) = words.all { measurer.measure(it, s, softWrap = false, maxLines = 1).size.width <= width } &&
                !measurer.measure(text, s, maxLines = n, constraints = Constraints(maxWidth = width)).hasVisualOverflow
            (max downTo (if (lines > 1) max * 7 / 10 else 18) step 2).firstOrNull { fits(at(it), 1) }?.let(::at)
                ?: (max * 9 / 10 downTo 18 step 2).firstOrNull { fits(at(it), lines) }?.let(::at) ?: at(18)
        }
        Text(text, style = style, maxLines = lines, overflow = TextOverflow.Ellipsis)
    }
}

/** [Big], with room to wrap onto [lines] lines when a name is long. */
@Composable
fun BigFit(text: String, max: Int, lines: Int) = Big(text, max, Modifier.fillMaxWidth(), if (' ' in text) lines else 1)

/** A single line of condensed text at a fixed size, for rows. */
@Composable
fun Cond(text: String, size: Int, modifier: Modifier = Modifier, align: TextAlign = TextAlign.Start, lines: Int = 1) =
    Text(text, modifier, style = Condensed.copy(fontSize = size.sp, lineHeight = (size * 1.05f).sp), textAlign = align, maxLines = lines, overflow = TextOverflow.Ellipsis)

@Composable
fun faint(alpha: Float = .24f) = LocalContentColor.current.copy(alpha = alpha)

@Composable
fun Rule(modifier: Modifier = Modifier) = Spacer(modifier.fillMaxWidth().height(2.dp).background(faint()))

@Composable
fun TopBar(back: () -> Unit, end: @Composable RowScope.() -> Unit = {}) = Row(
    Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(start = 12.dp, end = 12.dp), verticalAlignment = Alignment.CenterVertically,
) {
    IconButton(back) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
    Spacer(Modifier.weight(1f))
    end()
}

@Composable
fun TextAction(text: String, onClick: () -> Unit) = Box(
    Modifier.heightIn(min = 48.dp).clip(RoundedCornerShape(12.dp)).clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp), Alignment.Center,
) { Text(text, fontWeight = FontWeight.Bold) }

@Composable
fun FollowAction(model: CrestModel, team: Team) = TextAction(if (model.prefs.isFollowed(team.id)) "Unfollow" else "Follow") { model.toggle(team) }

/** A ruled, tappable row inside the page margins. */
@Composable
fun Line(onClick: (() -> Unit)? = null, rule: Boolean = true, height: Dp = 56.dp, content: @Composable RowScope.() -> Unit) =
    Column(Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)) {
        if (rule) Rule(Modifier.padding(horizontal = Edge))
        Row(
            Modifier.fillMaxWidth().heightIn(min = height).padding(horizontal = Edge, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) { content() }
    }

@Composable
fun Section(title: String, trailing: @Composable RowScope.() -> Unit = {}) = Row(
    Modifier.fillMaxWidth().padding(start = Edge, end = Edge, top = 26.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically,
) { Cond(title, 30, Modifier.weight(1f)); trailing() }

@Composable
fun Num(text: String, width: Dp = 40.dp, bold: Boolean = false, small: Boolean = false) = Text(
    text, Modifier.width(width), style = LocalTextStyle.current.copy(fontFeatureSettings = "tnum"), textAlign = TextAlign.End,
    color = if (bold) LocalContentColor.current else faint(.78f), fontSize = if (small) 14.sp else 16.sp,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium, maxLines = 1, softWrap = false,
)

@Composable
fun Chips(labels: List<String>, selected: Int, modifier: Modifier = Modifier, pick: (Int) -> Unit) {
    val ink = LocalContentColor.current
    LazyRow(
        modifier.fillMaxWidth(), rememberLazyListState((selected - 1).coerceAtLeast(0)),
        contentPadding = PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        itemsIndexed(labels) { i, label ->
            Box(Modifier.heightIn(min = 48.dp).clickable(role = Role.Tab) { pick(i) }.semantics { this.selected = i == selected }, Alignment.Center) {
                Text(
                    label, Modifier.clip(CircleShape).background(if (i == selected) ink else ink.copy(alpha = .14f)).padding(horizontal = 14.dp, vertical = 7.dp),
                    color = if (i == selected) LocalGround.current else ink, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun Note(text: String, action: String? = null, onClick: () -> Unit = {}) = Row(
    Modifier.padding(horizontal = 14.dp, vertical = 6.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(faint(.12f))
        .then(if (action != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier).padding(16.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
) {
    Text(text, Modifier.weight(1f), fontSize = 16.sp)
    if (action != null) Text(action, fontWeight = FontWeight.Bold)
}

/** What to say when a sport has nothing to show, or nothing when all is well. */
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

/** A bar as long as its share of the leader's points. The [mine] row is filled with the ink color. */
@Composable
fun BarRow(team: Team, name: String, value: String, share: Float, mine: Boolean, onClick: () -> Unit) {
    val ink = LocalContentColor.current
    Box(Modifier.padding(bottom = 4.dp).fillMaxWidth().height(56.dp).clickable(onClick = onClick)) {
        Spacer(Modifier.fillMaxHeight().fillMaxWidth(if (mine) 1f else share.coerceIn(0f, 1f)).background(if (mine) ink else ink.copy(alpha = .17f)))
        Row(Modifier.fillMaxHeight().padding(horizontal = Edge), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            androidx.compose.runtime.CompositionLocalProvider(LocalContentColor provides if (mine) LocalGround.current else ink) {
                Disc(team.id, 38.dp)
                Cond(name, 34, Modifier.weight(1f))
                Cond(value, 38)
            }
        }
    }
}

/** A team you follow and what it does next, for the top of a sport's page. */
@Composable
fun NextRow(model: CrestModel, team: Team) {
    val events = model.eventsFor(team.id)
    val next = events.firstOrNull { it.phase == Phase.Live } ?: Blocks.next(events, model.now)
    Line({ model.openTeam(team) }, height = 88.dp) {
        val chess = team.id.startsWith("chess:")
        Disc(team.id, 64.dp)
        Column(Modifier.weight(1f)) {
            Cond(Blocks.shortName(team), if (chess) 25 else 38, lines = if (chess) 2 else 1)
            Text(if (next == null) "Nothing scheduled yet" else if (next.sport == Sport.Chess) next.detail else Blocks.opponent(team.id, next), Modifier.padding(top = 3.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (next != null) When(next, model)
    }
}

/** "Live", or the day over the time. */
@Composable
fun When(e: Event, model: CrestModel) {
    val at = when (e.phase) {
        Phase.Live -> "Live"
        Phase.Done -> e.start.day().relative()
        Phase.Upcoming -> e.start.moment(model.now).let { if (it.startsWith("In ")) it else it.replaceFirst(" ", "\n") }
    }
    Text(at, textAlign = TextAlign.End, fontWeight = if (e.phase == Phase.Live) FontWeight.Bold else FontWeight.Medium)
}

/** Both logos side by side, or no gap when neither side has one. */
@Composable
fun Pair(home: String, away: String) {
    val looks = LocalLooks.current
    if (looks.url(home) != null || looks.url(away) != null) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { Disc(home, 38.dp); Disc(away, 38.dp) }
}

/** One match in a list. */
@Composable
fun EventRow(e: Event, model: CrestModel) = Line({ model.openEvent(e) }, height = 76.dp) {
    if (e.home != null && e.away != null) Pair(e.home.id, e.away.id) else if (e.sport == Sport.Chess) Disc(e.id, 60.dp)
    Column(Modifier.weight(1f)) {
        Cond(if (e.sport == Sport.Chess) Chess.nameParts(e.title).first else e.heading, 25, lines = 2)
        val under = when { e.sport == Sport.Cricket && e.phase != Phase.Upcoming -> e.status; e.detail == e.league && e.sport == Sport.Football -> ""; e.sport == Sport.Chess -> listOf(Chess.nameParts(e.title).second, e.detail).filter { it.isNotEmpty() }.joinToString(", "); else -> e.detail }
        if (under.isNotEmpty()) Text(under, Modifier.padding(top = 3.dp), fontSize = 15.sp, lineHeight = 19.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    When(e, model)
}
